package com.drawguess.backend.room.dto;

import com.drawguess.backend.room.state.PlayerInfo;

public record PlayerDto(Long userId, String username, int score, boolean host) {

    public static PlayerDto from(PlayerInfo player, Long hostUserId) {
        return new PlayerDto(player.getUserId(), player.getUsername(), player.getScore(),
                player.getUserId().equals(hostUserId));
    }
}
