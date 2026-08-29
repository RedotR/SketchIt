package com.drawguess.backend.round;

import com.drawguess.backend.guess.GuessRepository;
import com.drawguess.backend.round.dto.GuessHistoryDto;
import com.drawguess.backend.round.dto.RoundHistoryDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read side of match history: reconstructs a room's completed rounds and
 * their guesses straight from Postgres. Deliberately independent of
 * RoomRegistry/RoomState -- history is durable and should still be
 * queryable after the in-memory room is long gone (server restart, or the
 * game simply ended a while ago).
 *
 * One query per round's guesses (N+1) rather than a join-fetch: a game is
 * at most a handful of rounds (one per player), so the extra round trips
 * are immaterial here. A JOIN FETCH would be the right fix if this needed
 * to scale to rooms with many more rounds.
 */
@Service
public class MatchHistoryQueryService {

    private final RoundRepository roundRepository;
    private final GuessRepository guessRepository;

    public MatchHistoryQueryService(RoundRepository roundRepository, GuessRepository guessRepository) {
        this.roundRepository = roundRepository;
        this.guessRepository = guessRepository;
    }

    @Transactional(readOnly = true)
    public List<RoundHistoryDto> getHistoryForRoom(Long roomId) {
        return roundRepository.findByRoomIdOrderByStartedAtAsc(roomId).stream()
                .map(round -> new RoundHistoryDto(
                        round.getDrawer().getUsername(),
                        round.getWord(),
                        round.getStartedAt(),
                        round.getEndedAt(),
                        guessRepository.findByRoundIdOrderByGuessedAtAsc(round.getId()).stream()
                                .map(guess -> new GuessHistoryDto(
                                        guess.getPlayer().getUsername(),
                                        guess.isWasCorrect(),
                                        guess.getPointsAwarded(),
                                        guess.getGuessedAt()))
                                .toList()))
                .toList();
    }
}
