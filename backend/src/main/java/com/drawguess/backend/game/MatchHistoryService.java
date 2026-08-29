package com.drawguess.backend.game;

import com.drawguess.backend.guess.Guess;
import com.drawguess.backend.guess.GuessRepository;
import com.drawguess.backend.room.RoomRepository;
import com.drawguess.backend.round.Round;
import com.drawguess.backend.round.RoundRepository;
import com.drawguess.backend.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Writes the durable match-history record (the `rounds`/`guesses` tables)
 * alongside -- but never driving -- live gameplay. GameService calls this at
 * the same points it already transitions state: a round starting (word
 * chosen), a guess landing, a round ending. Every call site there wraps this
 * in a try/catch, so a transient DB hiccup degrades to "this round's history
 * wasn't saved" instead of breaking the live game for everyone in the room.
 *
 * getReferenceById is used instead of findById for the foreign-key
 * associations (room/drawer/round/player): the ids all came from our own
 * already-validated in-memory state (RoomState/PlayerInfo), so there's no
 * need to SELECT an entity just to set a column that references its id.
 */
@Service
public class MatchHistoryService {

    private final RoundRepository roundRepository;
    private final GuessRepository guessRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;

    public MatchHistoryService(
            RoundRepository roundRepository,
            GuessRepository guessRepository,
            RoomRepository roomRepository,
            UserRepository userRepository) {
        this.roundRepository = roundRepository;
        this.guessRepository = guessRepository;
        this.roomRepository = roomRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Long recordRoundStart(Long roomId, Long drawerId, String word) {
        Round round = new Round(
                roomRepository.getReferenceById(roomId),
                userRepository.getReferenceById(drawerId),
                word,
                Instant.now());
        return roundRepository.save(round).getId();
    }

    @Transactional
    public void recordRoundEnd(Long persistedRoundId) {
        Round round = roundRepository.findById(persistedRoundId)
                .orElseThrow(() -> new IllegalArgumentException("No persisted round with id " + persistedRoundId));
        round.markEnded(Instant.now());
        roundRepository.save(round);
    }

    @Transactional
    public void recordGuess(Long persistedRoundId, Long playerId, boolean wasCorrect, int pointsAwarded) {
        Guess guess = new Guess(
                roundRepository.getReferenceById(persistedRoundId),
                userRepository.getReferenceById(playerId),
                Instant.now(),
                wasCorrect,
                pointsAwarded);
        guessRepository.save(guess);
    }
}
