package com.drawguess.backend.room.state;

import com.drawguess.backend.canvas.StrokeEvent;
import com.drawguess.backend.room.RoomStatus;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The live, fast-changing state of one room while it's active: who's
 * connected, the current drawer/word/round timer, and the accumulated
 * stroke list for the round in progress (used to replay the canvas for a
 * player who reconnects mid-round -- see CanvasController and RoomResponse).
 * None of that belongs in Postgres -- it's read on nearly every message and
 * only matters while the room is live.
 *
 * One RoomState per room lives in RoomRegistry's ConcurrentHashMap. Within a
 * single instance, `status` is CopyOnWriteArrayList/volatile-backed so reads
 * from many WebSocket sessions never block; the one truly compound
 * operation -- "add this player if the room isn't full" -- is synchronized
 * so two simultaneous joins can't both slip past the capacity check.
 *
 * Phase 3 adds the turn/round fields (currentRound, drawerIndex,
 * totalRounds). Every mutation of them goes through GameService, which
 * synchronizes on the RoomState instance itself for the duration of each
 * game action (a chat guess arriving, a word being chosen, the once-a-second
 * scheduler tick) -- coarse-grained, but game-state mutations are rare
 * compared to stroke events (which don't touch this lock at all), so a
 * single lock per room is simple and cheap rather than a bottleneck.
 */
public class RoomState {

    private final Long roomId;
    private final String code;
    private final Long hostUserId;
    private final List<PlayerInfo> players = new CopyOnWriteArrayList<>();
    private volatile RoomStatus status;
    private volatile RoundState currentRound;
    private volatile int drawerIndex = -1;
    private volatile int totalRounds;
    private final List<StrokeEvent> strokeHistory = new CopyOnWriteArrayList<>();

    // Defensive cap, not a security control -- a pathological (or malicious,
    // bypassing the client's own throttle) drawer publishing strokes as fast
    // as possible shouldn't be able to grow one room's memory unboundedly.
    // ~80s of drawing at the frontend's 30ms throttle is under 3,000 points;
    // this is generous headroom above that.
    private static final int MAX_STROKE_HISTORY = 20_000;

    public RoomState(Long roomId, String code, Long hostUserId) {
        this.roomId = roomId;
        this.code = code;
        this.hostUserId = hostUserId;
        this.status = RoomStatus.WAITING;
    }

    /** Returns true if the player was added; false if the room was already full. */
    public synchronized boolean addPlayerIfRoom(PlayerInfo player, int maxPlayers) {
        if (players.stream().anyMatch(p -> p.getUserId().equals(player.getUserId()))) {
            return true; // already in the room (e.g. rejoin) -- idempotent
        }
        if (players.size() >= maxPlayers) {
            return false;
        }
        players.add(player);
        return true;
    }

    public void removePlayer(Long userId) {
        players.removeIf(p -> p.getUserId().equals(userId));
    }

    public Optional<PlayerInfo> findPlayer(Long userId) {
        return players.stream().filter(p -> p.getUserId().equals(userId)).findFirst();
    }

    /**
     * WebSocket handlers only have the STOMP Principal's username (see
     * StompPrincipal) -- not a userId -- so membership checks on the
     * message path go through username rather than findPlayer(userId).
     */
    public boolean hasPlayerWithUsername(String username) {
        return players.stream().anyMatch(p -> p.getUsername().equals(username));
    }

    public Optional<PlayerInfo> findPlayerByUsername(String username) {
        return players.stream().filter(p -> p.getUsername().equals(username)).findFirst();
    }

    public List<PlayerInfo> getPlayers() {
        return List.copyOf(players);
    }

    public int getPlayerCount() {
        return players.size();
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getCode() {
        return code;
    }

    public Long getHostUserId() {
        return hostUserId;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
    }

    public RoundState getCurrentRound() {
        return currentRound;
    }

    public void setCurrentRound(RoundState currentRound) {
        this.currentRound = currentRound;
    }

    /** 0-based index of whose turn it is/was to draw, into getPlayers(). */
    public int getDrawerIndex() {
        return drawerIndex;
    }

    public void setDrawerIndex(int drawerIndex) {
        this.drawerIndex = drawerIndex;
    }

    /** Fixed once, when the host starts the game, to the player count at that moment. */
    public int getTotalRounds() {
        return totalRounds;
    }

    public void setTotalRounds(int totalRounds) {
        this.totalRounds = totalRounds;
    }

    public void appendStroke(StrokeEvent event) {
        if (strokeHistory.size() < MAX_STROKE_HISTORY) {
            strokeHistory.add(event);
        }
    }

    /** Everything drawn so far this round, in order -- replayed by a reconnecting client. */
    public List<StrokeEvent> getStrokeHistory() {
        return List.copyOf(strokeHistory);
    }

    /** Called at the start of each new round (see GameService.beginNextRound) so last round's drawing doesn't leak into this one. */
    public void clearStrokeHistory() {
        strokeHistory.clear();
    }
}
