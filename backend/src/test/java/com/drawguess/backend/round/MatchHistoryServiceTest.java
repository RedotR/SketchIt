package com.drawguess.backend.round;

import com.drawguess.backend.game.MatchHistoryService;
import com.drawguess.backend.room.Room;
import com.drawguess.backend.room.RoomRepository;
import com.drawguess.backend.round.dto.RoundHistoryDto;
import com.drawguess.backend.user.User;
import com.drawguess.backend.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the write side (MatchHistoryService, driven by GameService in
 * production) and the read side (MatchHistoryQueryService, exposed via
 * GET /api/rooms/{id}/history) agree on what actually landed in Postgres --
 * a real round trip through JPA rather than mocked repositories, since the
 * whole point of this phase is durable persistence.
 */
@SpringBootTest
@ActiveProfiles("test")
class MatchHistoryServiceTest {

    @Autowired
    private MatchHistoryService matchHistoryService;

    @Autowired
    private MatchHistoryQueryService matchHistoryQueryService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Test
    void recordsARoundAndItsGuesses_andReadsThemBackInOrder() {
        User drawer = userRepository.save(new User("history_drawer", "hash"));
        User guesser = userRepository.save(new User("history_guesser", "hash"));
        Room room = roomRepository.save(new Room("HIST01"));

        Long roundId = matchHistoryService.recordRoundStart(room.getId(), drawer.getId(), "castle");
        matchHistoryService.recordGuess(roundId, guesser.getId(), false, 0);
        matchHistoryService.recordGuess(roundId, guesser.getId(), true, 80);
        matchHistoryService.recordRoundEnd(roundId);

        List<RoundHistoryDto> history = matchHistoryQueryService.getHistoryForRoom(room.getId());

        assertThat(history).hasSize(1);
        RoundHistoryDto entry = history.get(0);
        assertThat(entry.drawerUsername()).isEqualTo("history_drawer");
        assertThat(entry.word()).isEqualTo("castle");
        assertThat(entry.startedAt()).isNotNull();
        assertThat(entry.endedAt()).isNotNull();

        assertThat(entry.guesses()).hasSize(2);
        assertThat(entry.guesses().get(0).wasCorrect()).isFalse();
        assertThat(entry.guesses().get(0).pointsAwarded()).isZero();
        assertThat(entry.guesses().get(1).wasCorrect()).isTrue();
        assertThat(entry.guesses().get(1).pointsAwarded()).isEqualTo(80);
        assertThat(entry.guesses()).allSatisfy(g -> assertThat(g.username()).isEqualTo("history_guesser"));
    }

    @Test
    void roomWithNoRounds_returnsEmptyHistory() {
        Room room = roomRepository.save(new Room("EMPTY1"));

        assertThat(matchHistoryQueryService.getHistoryForRoom(room.getId())).isEmpty();
    }

    @Test
    void multipleRounds_areReturnedInStartOrder() {
        User drawerA = userRepository.save(new User("history_drawer_a", "hash"));
        User drawerB = userRepository.save(new User("history_drawer_b", "hash"));
        Room room = roomRepository.save(new Room("MULTI01"));

        Long firstRoundId = matchHistoryService.recordRoundStart(room.getId(), drawerA.getId(), "apple");
        matchHistoryService.recordRoundEnd(firstRoundId);
        Long secondRoundId = matchHistoryService.recordRoundStart(room.getId(), drawerB.getId(), "banana");
        matchHistoryService.recordRoundEnd(secondRoundId);

        List<RoundHistoryDto> history = matchHistoryQueryService.getHistoryForRoom(room.getId());

        assertThat(history).hasSize(2);
        assertThat(history.get(0).word()).isEqualTo("apple");
        assertThat(history.get(1).word()).isEqualTo("banana");
    }
}
