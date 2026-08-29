package com.drawguess.backend.round.dto;

import java.time.Instant;

public record GuessHistoryDto(
        String username,
        boolean wasCorrect,
        int pointsAwarded,
        Instant guessedAt
) {
}
