package com.drawguess.backend.game.dto;

/** Server -> sender only, via /user/queue/errors (see GameController). */
public record ErrorMessage(String message) {
}
