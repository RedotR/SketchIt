package com.drawguess.backend.round.dto;

import java.time.Instant;
import java.util.List;

public record RoundHistoryDto(
        String drawerUsername,
        String word,
        Instant startedAt,
        Instant endedAt,
        List<GuessHistoryDto> guesses
) {
}
