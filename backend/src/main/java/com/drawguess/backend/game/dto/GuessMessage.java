package com.drawguess.backend.game.dto;

/** Client -> server payload for /app/room/{roomId}/guess. */
public record GuessMessage(String text) {
}
