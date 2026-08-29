package com.drawguess.backend.game;

/**
 * Thrown for a game action that's invalid in a way the sender should be told
 * about (e.g. "only the host can start the game") -- as opposed to a stale
 * or racy message (e.g. a guess arriving just after the round ended), which
 * GameService simply drops rather than raising an error for. Caught by
 * GameController's @MessageExceptionHandler and routed back to just the
 * sender via /user/queue/errors.
 */
public class GameActionException extends RuntimeException {
    public GameActionException(String message) {
        super(message);
    }
}
