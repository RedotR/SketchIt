package com.drawguess.backend.room;

/**
 * Server-driven room lifecycle. The server is the single source of truth for
 * transitions -- clients only ever render whatever state they're told. This
 * enum models the *persisted* status; per-round detail (current drawer, live
 * strokes, timer) lives in the in-memory RoomState, not in Postgres.
 *
 * WAITING --(host starts / enough players)--> CHOOSING_WORD --(word picked)--> DRAWING
 *   --(timer ends or everyone guessed)--> ROUND_END --(more rounds left)--> CHOOSING_WORD
 *   ROUND_END --(no rounds left)--> GAME_END
 */
public enum RoomStatus {
    WAITING,
    CHOOSING_WORD,
    DRAWING,
    ROUND_END,
    GAME_END
}
