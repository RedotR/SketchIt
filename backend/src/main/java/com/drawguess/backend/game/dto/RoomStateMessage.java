package com.drawguess.backend.game.dto;

import com.drawguess.backend.room.RoomStatus;

/**
 * Broadcast on /topic/room/{roomId}/state on every phase transition AND
 * once a second while a round is live (GameScheduler's tick) -- the server
 * is the only clock; the client just renders whatever secondsRemaining it's
 * last told (see the class comment on GameService).
 *
 * Fields are only meaningful for certain statuses; everything else is null:
 *  - maskedWord   : DRAWING only (underscored hint, revealed a bit over time)
 *  - revealedWord : ROUND_END only (round's over, show everyone the answer)
 *  - drawerUserId/Username, roundNumber, totalRounds : set from CHOOSING_WORD
 *    through ROUND_END; null in WAITING/GAME_END
 *  - secondsRemaining : set whenever the current phase has a deadline
 *    (CHOOSING_WORD, DRAWING, ROUND_END); null in WAITING/GAME_END
 */
public record RoomStateMessage(
        RoomStatus status,
        Integer roundNumber,
        Integer totalRounds,
        Long drawerUserId,
        String drawerUsername,
        String maskedWord,
        String revealedWord,
        Integer secondsRemaining
) {
}
