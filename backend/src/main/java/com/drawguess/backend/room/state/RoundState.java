package com.drawguess.backend.room.state;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Everything specific to one player's turn as drawer: the word (and the
 * options it was chosen from), who's guessed it correctly so far, and when
 * the current phase (choosing / drawing / round-end display) times out.
 * Lives on RoomState.currentRound and is replaced wholesale at the start of
 * each turn.
 *
 * persistedRoundId links this live round to its durable row: GameService
 * persists a Round the moment the word is chosen (see MatchHistoryService)
 * and stores the generated id here, so later guesses/round-end in the same
 * turn know which row to attach to without a lookup.
 */
public class RoundState {

    private final int roundNumber;
    private final Long drawerUserId;
    private final String drawerUsername;
    private final List<String> wordOptions;
    private final Set<Long> correctGuesserUserIds = ConcurrentHashMap.newKeySet();

    private volatile String word;
    private volatile Instant phaseEndsAt;
    private volatile Long persistedRoundId;

    public RoundState(int roundNumber, Long drawerUserId, String drawerUsername, List<String> wordOptions) {
        this.roundNumber = roundNumber;
        this.drawerUserId = drawerUserId;
        this.drawerUsername = drawerUsername;
        this.wordOptions = List.copyOf(wordOptions);
    }

    public void markGuessedCorrectly(Long userId) {
        correctGuesserUserIds.add(userId);
    }

    public boolean hasGuessedCorrectly(Long userId) {
        return correctGuesserUserIds.contains(userId);
    }

    public int getCorrectGuesserCount() {
        return correctGuesserUserIds.size();
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public Long getDrawerUserId() {
        return drawerUserId;
    }

    public String getDrawerUsername() {
        return drawerUsername;
    }

    public List<String> getWordOptions() {
        return wordOptions;
    }

    public String getWord() {
        return word;
    }

    public void setWord(String word) {
        this.word = word;
    }

    public Instant getPhaseEndsAt() {
        return phaseEndsAt;
    }

    public void setPhaseEndsAt(Instant phaseEndsAt) {
        this.phaseEndsAt = phaseEndsAt;
    }

    /** Null if this round's word hasn't been chosen yet, or if persisting it failed (see GameService). */
    public Long getPersistedRoundId() {
        return persistedRoundId;
    }

    public void setPersistedRoundId(Long persistedRoundId) {
        this.persistedRoundId = persistedRoundId;
    }
}
