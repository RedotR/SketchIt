package com.drawguess.backend.game;

import com.drawguess.backend.game.dto.ChatMessage;
import com.drawguess.backend.game.dto.RoomStateMessage;
import com.drawguess.backend.game.dto.WordOptionsMessage;
import com.drawguess.backend.room.RoomBroadcaster;
import com.drawguess.backend.room.RoomStatus;
import com.drawguess.backend.room.state.PlayerInfo;
import com.drawguess.backend.room.state.RoomRegistry;
import com.drawguess.backend.room.state.RoomState;
import com.drawguess.backend.room.state.RoundState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Owns every transition of the room state machine
 * (WAITING -> CHOOSING_WORD -> DRAWING -> ROUND_END -> ... -> GAME_END) and
 * everything that happens inside a round: word selection, guess scoring, and
 * the countdown. Two kinds of caller drive it, and both funnel through the
 * same synchronized(state) sections so they can never race each other:
 *  - GameController, for actions a player took (start/chooseWord/guess)
 *  - GameScheduler's once-a-second tick(), for time passing (timeouts)
 *
 * The server is the only clock: every transition (including "10 seconds
 * left") is broadcast from here, and the client (see frontend's GamePage)
 * only ever renders the last state message it received -- it never counts
 * down on its own.
 */
@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);

    private static final int GUESS_MAX_POINTS = 100;
    private static final int GUESS_MIN_POINTS = 20;
    private static final int DRAWER_POINTS_PER_GUESSER = 10;
    private static final int WORD_OPTIONS_COUNT = 3;

    private final RoomRegistry roomRegistry;
    private final WordBank wordBank;
    private final SimpMessagingTemplate messagingTemplate;
    private final RoomBroadcaster roomBroadcaster;
    private final MatchHistoryService matchHistoryService;

    @Value("${app.room.min-players}")
    private int minPlayers;

    @Value("${app.round.choosing-seconds}")
    private int choosingSeconds;

    @Value("${app.round.drawing-seconds}")
    private int drawingSeconds;

    @Value("${app.round.round-end-seconds}")
    private int roundEndSeconds;

    public GameService(
            RoomRegistry roomRegistry,
            WordBank wordBank,
            SimpMessagingTemplate messagingTemplate,
            RoomBroadcaster roomBroadcaster,
            MatchHistoryService matchHistoryService) {
        this.roomRegistry = roomRegistry;
        this.wordBank = wordBank;
        this.messagingTemplate = messagingTemplate;
        this.roomBroadcaster = roomBroadcaster;
        this.matchHistoryService = matchHistoryService;
    }

    public void startGame(Long roomId, String requesterUsername) {
        RoomState state = requireRoom(roomId);
        synchronized (state) {
            if (state.getStatus() != RoomStatus.WAITING) {
                return; // already started -- a double-click, not an error
            }
            if (!state.getHostUserId().equals(userIdOf(state, requesterUsername))) {
                throw new GameActionException("Only the host can start the game");
            }
            if (state.getPlayerCount() < minPlayers) {
                throw new GameActionException("Need at least " + minPlayers + " players to start");
            }

            state.setTotalRounds(state.getPlayerCount());
            state.setDrawerIndex(-1);
            beginNextRound(state);
        }
    }

    public void chooseWord(Long roomId, String requesterUsername, String word) {
        RoomState state = requireRoom(roomId);
        synchronized (state) {
            RoundState round = state.getCurrentRound();
            if (state.getStatus() != RoomStatus.CHOOSING_WORD || round == null) {
                return; // stale message from a phase that's already moved on
            }
            if (!round.getDrawerUsername().equals(requesterUsername)) {
                return; // not this player's turn -- ignore rather than error, likely a stale client
            }
            if (word == null || !round.getWordOptions().contains(word)) {
                return; // must be one of the three options actually offered
            }
            applyChosenWord(state, round, word);
        }
    }

    public void submitGuess(Long roomId, String requesterUsername, String text) {
        RoomState state = requireRoom(roomId);
        synchronized (state) {
            if (state.getStatus() != RoomStatus.DRAWING) {
                return;
            }
            RoundState round = state.getCurrentRound();
            if (round == null || round.getWord() == null) {
                return;
            }
            if (round.getDrawerUsername().equals(requesterUsername)) {
                return; // the drawer can't guess their own word
            }

            PlayerInfo guesser = state.findPlayerByUsername(requesterUsername).orElse(null);
            if (guesser == null || round.hasGuessedCorrectly(guesser.getUserId())) {
                return; // not a room member, or already solved it this round
            }

            String trimmed = text == null ? "" : text.trim();
            if (trimmed.isEmpty()) {
                return;
            }

            if (!GuessMatcher.matches(trimmed, round.getWord())) {
                recordGuessSafely(round, guesser.getUserId(), false, 0);
                broadcastChat(roomId, ChatMessage.chat(requesterUsername, trimmed));
                return;
            }

            awardCorrectGuess(state, round, guesser);
        }
    }

    private void awardCorrectGuess(RoomState state, RoundState round, PlayerInfo guesser) {
        round.markGuessedCorrectly(guesser.getUserId());

        int points = GUESS_MIN_POINTS
                + (int) Math.round((GUESS_MAX_POINTS - GUESS_MIN_POINTS) * remainingFraction(round, drawingSeconds));
        guesser.addScore(points);
        recordGuessSafely(round, guesser.getUserId(), true, points);

        state.findPlayer(round.getDrawerUserId())
                .ifPresent(drawer -> drawer.addScore(DRAWER_POINTS_PER_GUESSER));

        broadcastChat(state.getRoomId(), ChatMessage.correctGuess(guesser.getUsername()));
        roomBroadcaster.broadcastScores(state);

        boolean everyoneHasGuessed = state.getPlayers().stream()
                .filter(p -> !p.getUserId().equals(round.getDrawerUserId()))
                .allMatch(p -> round.hasGuessedCorrectly(p.getUserId()));

        if (everyoneHasGuessed) {
            endRound(state); // no reason to wait out the clock
        }
    }

    /** Invoked once a second, for every room, by GameScheduler. */
    public void tick(RoomState state) {
        synchronized (state) {
            switch (state.getStatus()) {
                case CHOOSING_WORD -> tickChoosingWord(state);
                case DRAWING -> tickDrawing(state);
                case ROUND_END -> tickRoundEnd(state);
                default -> {
                    // WAITING / GAME_END: nothing time-based to do
                }
            }
        }
    }

    private void tickChoosingWord(RoomState state) {
        RoundState round = state.getCurrentRound();
        if (round == null) return;

        if (Instant.now().isAfter(round.getPhaseEndsAt())) {
            // Drawer went AFK or is thinking too long -- auto-pick the first
            // option so one slow player can't stall the whole room forever.
            applyChosenWord(state, round, round.getWordOptions().get(0));
        } else {
            broadcastState(state); // keeps everyone's "choosing..." countdown moving
        }
    }

    private void tickDrawing(RoomState state) {
        RoundState round = state.getCurrentRound();
        if (round == null) return;

        if (Instant.now().isAfter(round.getPhaseEndsAt())) {
            endRound(state);
        } else {
            broadcastState(state); // countdown + progressively-revealed hint
        }
    }

    private void tickRoundEnd(RoomState state) {
        RoundState round = state.getCurrentRound();
        if (round != null && Instant.now().isAfter(round.getPhaseEndsAt())) {
            beginNextRound(state);
        }
    }

    private void applyChosenWord(RoomState state, RoundState round, String word) {
        round.setWord(word);
        state.setStatus(RoomStatus.DRAWING);
        round.setPhaseEndsAt(Instant.now().plusSeconds(drawingSeconds));

        try {
            round.setPersistedRoundId(matchHistoryService.recordRoundStart(state.getRoomId(), round.getDrawerUserId(), word));
        } catch (Exception e) {
            log.warn("Failed to persist round start for room {}", state.getRoomId(), e);
        }

        broadcastState(state);
    }

    private void endRound(RoomState state) {
        RoundState round = state.getCurrentRound();
        state.setStatus(RoomStatus.ROUND_END);
        round.setPhaseEndsAt(Instant.now().plusSeconds(roundEndSeconds));
        recordRoundEndSafely(round);
        broadcastChat(state.getRoomId(), ChatMessage.system("The word was: " + round.getWord().toUpperCase()));
        broadcastState(state);
    }

    private void beginNextRound(RoomState state) {
        int nextIndex = state.getDrawerIndex() + 1;
        List<PlayerInfo> players = state.getPlayers();

        state.clearStrokeHistory(); // last round's drawing shouldn't bleed into the next one

        if (nextIndex >= state.getTotalRounds() || players.isEmpty()) {
            state.setStatus(RoomStatus.GAME_END);
            state.setCurrentRound(null);
            broadcastState(state);
            return;
        }

        PlayerInfo drawer = players.get(nextIndex % players.size());
        state.setDrawerIndex(nextIndex);

        List<String> options = wordBank.pickOptions(WORD_OPTIONS_COUNT);
        RoundState round = new RoundState(nextIndex + 1, drawer.getUserId(), drawer.getUsername(), options);
        round.setPhaseEndsAt(Instant.now().plusSeconds(choosingSeconds));
        state.setCurrentRound(round);
        state.setStatus(RoomStatus.CHOOSING_WORD);

        messagingTemplate.convertAndSendToUser(drawer.getUsername(), "/queue/wordOptions", new WordOptionsMessage(options));
        broadcastState(state);
    }

    private void broadcastState(RoomState state) {
        RoundState round = state.getCurrentRound();
        RoomStatus status = state.getStatus();

        String maskedWord = (status == RoomStatus.DRAWING && round != null && round.getWord() != null)
                ? WordMasker.mask(round.getWord(), 1.0 - remainingFraction(round, drawingSeconds))
                : null;
        String revealedWord = (status == RoomStatus.ROUND_END && round != null) ? round.getWord() : null;
        Integer secondsRemaining = round == null ? null : secondsRemaining(round);

        RoomStateMessage message = new RoomStateMessage(
                status,
                round != null ? round.getRoundNumber() : null,
                state.getTotalRounds() == 0 ? null : state.getTotalRounds(),
                round != null ? round.getDrawerUserId() : null,
                round != null ? round.getDrawerUsername() : null,
                maskedWord,
                revealedWord,
                secondsRemaining);

        messagingTemplate.convertAndSend("/topic/room/" + state.getRoomId() + "/state", message);
    }

    private void broadcastChat(Long roomId, ChatMessage message) {
        messagingTemplate.convertAndSend("/topic/room/" + roomId + "/chat", message);
    }

    private void recordGuessSafely(RoundState round, Long playerId, boolean wasCorrect, int points) {
        Long persistedRoundId = round.getPersistedRoundId();
        if (persistedRoundId == null) {
            return; // round-start persistence itself already failed for this round
        }
        try {
            matchHistoryService.recordGuess(persistedRoundId, playerId, wasCorrect, points);
        } catch (Exception e) {
            log.warn("Failed to persist guess for round {}", persistedRoundId, e);
        }
    }

    private void recordRoundEndSafely(RoundState round) {
        Long persistedRoundId = round.getPersistedRoundId();
        if (persistedRoundId == null) {
            return;
        }
        try {
            matchHistoryService.recordRoundEnd(persistedRoundId);
        } catch (Exception e) {
            log.warn("Failed to persist round end for round {}", persistedRoundId, e);
        }
    }

    private double remainingFraction(RoundState round, int totalSeconds) {
        if (round.getPhaseEndsAt() == null || totalSeconds <= 0) return 0;
        long remaining = Math.max(0, Duration.between(Instant.now(), round.getPhaseEndsAt()).getSeconds());
        return Math.min(1.0, (double) remaining / totalSeconds);
    }

    private int secondsRemaining(RoundState round) {
        if (round.getPhaseEndsAt() == null) return 0;
        return (int) Math.max(0, Duration.between(Instant.now(), round.getPhaseEndsAt()).getSeconds());
    }

    private Long userIdOf(RoomState state, String username) {
        return state.findPlayerByUsername(username).map(PlayerInfo::getUserId).orElse(null);
    }

    private RoomState requireRoom(Long roomId) {
        return roomRegistry.find(roomId).orElseThrow(() -> new GameActionException("Room not found"));
    }
}
