package com.drawguess.backend.room.dto;

import com.drawguess.backend.canvas.StrokeEvent;
import com.drawguess.backend.room.RoomStatus;
import com.drawguess.backend.room.state.RoomState;

import java.util.List;

public record RoomResponse(
        Long id,
        String code,
        RoomStatus status,
        int playerCount,
        int maxPlayers,
        List<PlayerDto> players,
        // Empty outside an active round. Non-empty here is what lets a
        // client that just (re)loaded this room -- most importantly on a
        // hard refresh mid-round, when router state carrying the room is
        // gone -- replay the canvas instead of starting from blank.
        List<StrokeEvent> strokeHistory
) {
    public static RoomResponse from(RoomState state, int maxPlayers) {
        List<PlayerDto> players = state.getPlayers().stream()
                .map(p -> PlayerDto.from(p, state.getHostUserId()))
                .toList();

        return new RoomResponse(state.getRoomId(), state.getCode(), state.getStatus(),
                state.getPlayerCount(), maxPlayers, players, state.getStrokeHistory());
    }
}
