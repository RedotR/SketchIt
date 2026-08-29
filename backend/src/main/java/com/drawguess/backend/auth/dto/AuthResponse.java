package com.drawguess.backend.auth.dto;

public record AuthResponse(
        String token,
        Long userId,
        String username
) {
}
