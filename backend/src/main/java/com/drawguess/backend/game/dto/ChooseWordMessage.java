package com.drawguess.backend.game.dto;

/** Client -> server payload for /app/room/{roomId}/chooseWord. */
public record ChooseWordMessage(String word) {
}
