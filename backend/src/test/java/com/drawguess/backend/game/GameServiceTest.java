package com.drawguess.backend.game;

import com.drawguess.backend.canvas.StrokeEvent;
import com.drawguess.backend.room.RoomBroadcaster;
import com.drawguess.backend.room.RoomStatus;
import com.drawguess.backend.room.state.PlayerInfo;
import com.drawguess.backend.room.state.RoomRegistry;
import com.drawguess.backend.room.state.RoomState;
import com.drawguess.backend.room.state.RoundState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Exercises GameService's state-machine logic directly (no WebSocket/HTTP
 * layer, no real @Scheduled timer) by calling its public methods against a
 * real RoomState/RoomRegistry and asserting on the resulting state plus what
 * got broadcast. SimpMessagingTemplate is mocked since there's no real STOMP
 * session to deliver to in a unit test.
 */
class GameServiceTest {

    private static final int MIN_PLAYERS = 3;
    private static final long PERSISTED_ROUND_ID = 999L;

    private RoomRegistry roomRegistry;
    private SimpMessagingTemplate messagingTemplate;
    private MatchHistoryService matchHistoryService;
    private GameService gameService;
    private RoomState room;

    @BeforeEach
    void setUp() {
        roomRegistry = new RoomRegistry();
        messagingTemplate = mock(SimpMessagingTemplate.class);
        RoomBroadcaster roomBroadcaster = mock(RoomBroadcaster.class);
        matchHistoryService = mock(MatchHistoryService.class);
        when(matchHistoryService.recordRoundStart(anyLong(), anyLong(), any())).thenReturn(PERSISTED_ROUND_ID);

        gameService = new GameService(roomRegistry, new WordBank(), messagingTemplate, roomBroadcaster, matchHistoryService);
        ReflectionTestUtils.setField(gameService, "minPlayers", MIN_PLAYERS);
        ReflectionTestUtils.setField(gameService, "choosingSeconds", 15);
        ReflectionTestUtils.setField(gameService, "drawingSeconds", 80);
        ReflectionTestUtils.setField(gameService, "roundEndSeconds", 5);

        room = new RoomState(1L, "ABC123", 100L); // userId 100 = host
        room.addPlayerIfRoom(new PlayerInfo(100L, "host"), 8);
        room.addPlayerIfRoom(new PlayerInfo(101L, "alice"), 8);
        room.addPlayerIfRoom(new PlayerInfo(102L, "bob"), 8);
        roomRegistry.put(room);
    }

    @Test
    void startGame_rejectsNonHost() {
        assertThatThrownBy(() -> gameService.startGame(1L, "alice"))
                .isInstanceOf(GameActionException.class)
                .hasMessageContaining("host");
        assertThat(room.getStatus()).isEqualTo(RoomStatus.WAITING);
    }

    @Test
    void startGame_rejectsBelowMinPlayers() {
        RoomState smallRoom = new RoomState(2L, "SMALL1", 200L);
        smallRoom.addPlayerIfRoom(new PlayerInfo(200L, "solo"), 8);
        roomRegistry.put(smallRoom);

        assertThatThrownBy(() -> gameService.startGame(2L, "solo"))
                .isInstanceOf(GameActionException.class)
                .hasMessageContaining("at least");
    }

    @Test
    void startGame_byHost_movesToChoosingWordAndPrivatelySendsOptionsToDrawer() {
        gameService.startGame(1L, "host");

        assertThat(room.getStatus()).isEqualTo(RoomStatus.CHOOSING_WORD);
        assertThat(room.getTotalRounds()).isEqualTo(3);

        RoundState round = room.getCurrentRound();
        assertThat(round).isNotNull();
        assertThat(round.getDrawerUsername()).isEqualTo("host"); // first player added draws first
        assertThat(round.getWordOptions()).hasSize(3);
        assertThat(round.getWord()).isNull(); // not chosen yet

        verify(messagingTemplate).convertAndSendToUser(eq("host"), eq("/queue/wordOptions"), any());
        verify(messagingTemplate).convertAndSend(eq("/topic/room/1/state"), any(Object.class));
    }

    @Test
    void chooseWord_ignoresAnyoneButTheCurrentDrawer() {
        gameService.startGame(1L, "host");
        String offered = room.getCurrentRound().getWordOptions().get(0);

        gameService.chooseWord(1L, "alice", offered); // alice isn't the drawer

        assertThat(room.getStatus()).isEqualTo(RoomStatus.CHOOSING_WORD);
        assertThat(room.getCurrentRound().getWord()).isNull();
    }

    @Test
    void chooseWord_byDrawer_startsDrawingPhase() {
        gameService.startGame(1L, "host");
        String offered = room.getCurrentRound().getWordOptions().get(0);

        gameService.chooseWord(1L, "host", offered);

        assertThat(room.getStatus()).isEqualTo(RoomStatus.DRAWING);
        assertThat(room.getCurrentRound().getWord()).isEqualTo(offered);
    }

    @Test
    void submitGuess_fromTheDrawer_isIgnored() {
        String word = startAndChooseWord();

        gameService.submitGuess(1L, "host", word);

        assertThat(room.getCurrentRound().hasGuessedCorrectly(100L)).isFalse();
    }

    @Test
    void submitGuess_incorrect_broadcastsChatButAwardsNoPoints() {
        startAndChooseWord();

        gameService.submitGuess(1L, "alice", "definitely-not-the-word-xyz");

        assertThat(room.findPlayer(101L).orElseThrow().getScore()).isZero();
        verify(messagingTemplate).convertAndSend(eq("/topic/room/1/chat"), any(Object.class));
    }

    @Test
    void submitGuess_correct_awardsPointsToGuesserAndDrawer() {
        String word = startAndChooseWord();

        gameService.submitGuess(1L, "alice", word.toUpperCase()); // exact match, case-insensitive

        assertThat(room.getCurrentRound().hasGuessedCorrectly(101L)).isTrue();
        assertThat(room.findPlayer(101L).orElseThrow().getScore()).isBetween(20, 100);
        assertThat(room.findPlayer(100L).orElseThrow().getScore()).isEqualTo(10); // drawer's per-guesser bonus
        assertThat(room.getStatus()).isEqualTo(RoomStatus.DRAWING); // bob hasn't guessed yet
    }

    @Test
    void submitGuess_typoWithinOneEditIsAccepted_forLongEnoughWords() {
        String word = pickLongWordAndChoose(); // ensures a word >= 4 chars so fuzzy matching applies
        String typo = word.substring(0, word.length() - 1); // one character short = edit distance 1

        gameService.submitGuess(1L, "alice", typo);

        assertThat(room.getCurrentRound().hasGuessedCorrectly(101L)).isTrue();
    }

    @Test
    void submitGuess_everyoneCorrect_endsRoundImmediatelyWithoutWaitingForTimer() {
        String word = startAndChooseWord();

        gameService.submitGuess(1L, "alice", word);
        gameService.submitGuess(1L, "bob", word);

        assertThat(room.getStatus()).isEqualTo(RoomStatus.ROUND_END);
    }

    @Test
    void submitGuess_sameCorrectPlayerTwice_isIdempotent() {
        String word = startAndChooseWord();

        gameService.submitGuess(1L, "alice", word);
        int scoreAfterFirst = room.findPlayer(101L).orElseThrow().getScore();
        gameService.submitGuess(1L, "alice", word);
        int scoreAfterSecond = room.findPlayer(101L).orElseThrow().getScore();

        assertThat(scoreAfterSecond).isEqualTo(scoreAfterFirst);
    }

    @Test
    void tick_afterChoosingWordDeadlinePasses_autoPicksFirstOptionSoTheGameDoesNotStall() {
        gameService.startGame(1L, "host");
        RoundState round = room.getCurrentRound();
        String firstOption = round.getWordOptions().get(0);
        round.setPhaseEndsAt(Instant.now().minusSeconds(1)); // force the deadline to already be past

        gameService.tick(room);

        assertThat(room.getStatus()).isEqualTo(RoomStatus.DRAWING);
        assertThat(room.getCurrentRound().getWord()).isEqualTo(firstOption);
    }

    @Test
    void tick_doesNothingBeforeTheChoosingWordDeadline() {
        gameService.startGame(1L, "host");
        gameService.tick(room); // deadline (15s out) hasn't passed yet
        assertThat(room.getStatus()).isEqualTo(RoomStatus.CHOOSING_WORD);
        assertThat(room.getCurrentRound().getWord()).isNull();
    }

    @Test
    void tick_afterDrawingDeadlinePasses_endsTheRoundAndRevealsTheWord() {
        startAndChooseWord();
        room.getCurrentRound().setPhaseEndsAt(Instant.now().minusSeconds(1));

        gameService.tick(room);

        assertThat(room.getStatus()).isEqualTo(RoomStatus.ROUND_END);
    }

    @Test
    void tick_afterRoundEndDeadlinePasses_startsTheNextDrawersTurn() {
        startAndChooseWord();
        room.getCurrentRound().setPhaseEndsAt(Instant.now().minusSeconds(1));
        gameService.tick(room); // DRAWING -> ROUND_END
        room.getCurrentRound().setPhaseEndsAt(Instant.now().minusSeconds(1));

        gameService.tick(room); // ROUND_END -> next CHOOSING_WORD

        assertThat(room.getStatus()).isEqualTo(RoomStatus.CHOOSING_WORD);
        assertThat(room.getCurrentRound().getRoundNumber()).isEqualTo(2);
        assertThat(room.getCurrentRound().getDrawerUsername()).isEqualTo("alice"); // second player added
    }

    @Test
    void tick_afterFinalRoundEnds_movesToGameEnd() {
        // Fast-forward through all 3 players' turns (3 players = 3 total rounds).
        for (int i = 0; i < 3; i++) {
            if (room.getStatus() == RoomStatus.WAITING) {
                gameService.startGame(1L, "host");
            }
            room.getCurrentRound().setPhaseEndsAt(Instant.now().minusSeconds(1));
            gameService.tick(room); // CHOOSING_WORD -> DRAWING (auto-picked)
            room.getCurrentRound().setPhaseEndsAt(Instant.now().minusSeconds(1));
            gameService.tick(room); // DRAWING -> ROUND_END
            room.getCurrentRound().setPhaseEndsAt(Instant.now().minusSeconds(1));
            gameService.tick(room); // ROUND_END -> next round, or GAME_END on the last one
        }

        assertThat(room.getStatus()).isEqualTo(RoomStatus.GAME_END);
        assertThat(room.getCurrentRound()).isNull();
    }

    @Test
    void chooseWord_persistsRoundStart() {
        gameService.startGame(1L, "host");
        String word = room.getCurrentRound().getWordOptions().get(0);

        gameService.chooseWord(1L, "host", word);

        verify(matchHistoryService).recordRoundStart(1L, 100L, word);
        assertThat(room.getCurrentRound().getPersistedRoundId()).isEqualTo(PERSISTED_ROUND_ID);
    }

    @Test
    void submitGuess_incorrect_persistsAZeroPointGuess() {
        startAndChooseWord();

        gameService.submitGuess(1L, "alice", "definitely-not-the-word-xyz");

        verify(matchHistoryService).recordGuess(PERSISTED_ROUND_ID, 101L, false, 0);
    }

    @Test
    void submitGuess_correct_persistsTheAwardedPoints() {
        String word = startAndChooseWord();

        gameService.submitGuess(1L, "alice", word);

        int awarded = room.findPlayer(101L).orElseThrow().getScore();
        verify(matchHistoryService).recordGuess(PERSISTED_ROUND_ID, 101L, true, awarded);
    }

    @Test
    void roundEnd_persistsRoundEnd() {
        String word = startAndChooseWord();

        gameService.submitGuess(1L, "alice", word);
        gameService.submitGuess(1L, "bob", word); // everyone's guessed -> round ends immediately

        verify(matchHistoryService).recordRoundEnd(PERSISTED_ROUND_ID);
    }

    @Test
    void guess_beforeWordIsChosen_neverReachesPersistence() {
        gameService.startGame(1L, "host"); // still CHOOSING_WORD, no word yet

        gameService.submitGuess(1L, "alice", "anything");

        verify(matchHistoryService, never()).recordGuess(anyLong(), anyLong(), anyBoolean(), anyInt());
    }

    @Test
    void beginNextRound_clearsThePreviousRoundsStrokeHistory() {
        String word = startAndChooseWord();
        room.appendStroke(new StrokeEvent(0.1, 0.1, StrokeEvent.StrokeType.START, "#000", 4));
        assertThat(room.getStrokeHistory()).isNotEmpty();

        gameService.submitGuess(1L, "alice", word);
        gameService.submitGuess(1L, "bob", word); // everyone's guessed -> ROUND_END
        room.getCurrentRound().setPhaseEndsAt(Instant.now().minusSeconds(1));
        gameService.tick(room); // ROUND_END -> next round begins

        assertThat(room.getStrokeHistory()).isEmpty();
    }

    private String startAndChooseWord() {
        gameService.startGame(1L, "host");
        String word = room.getCurrentRound().getWordOptions().get(0);
        gameService.chooseWord(1L, "host", word);
        return word;
    }

    private String pickLongWordAndChoose() {
        gameService.startGame(1L, "host");
        String word = room.getCurrentRound().getWordOptions().stream()
                .filter(w -> w.length() >= 4)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("expected at least one word >= 4 chars"));
        gameService.chooseWord(1L, "host", word);
        return word;
    }
}
