package com.drawguess.backend.room;

import com.drawguess.backend.room.dto.PlayerDto;
import com.drawguess.backend.room.state.RoomState;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Publishes the current roster + scores on /topic/room/{id}/scores. Shared
 * by RoomService (so a join/leave updates everyone's WAITING-room player
 * list live) and GameService (so a scored guess updates the scoreboard) --
 * both just need "tell the room who's here and what they've got," which is
 * really a room-state concern rather than a game-logic one, hence living
 * here instead of on GameService.
 */
@Component
public class RoomBroadcaster {

    private final SimpMessagingTemplate messagingTemplate;

    public RoomBroadcaster(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void broadcastScores(RoomState state) {
        List<PlayerDto> players = state.getPlayers().stream()
                .map(p -> PlayerDto.from(p, state.getHostUserId()))
                .toList();
        messagingTemplate.convertAndSend("/topic/room/" + state.getRoomId() + "/scores", players);
    }
}
