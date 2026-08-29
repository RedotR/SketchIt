package com.drawguess.backend.canvas;

import com.drawguess.backend.room.RoomStatus;
import com.drawguess.backend.room.state.RoomRegistry;
import com.drawguess.backend.room.state.RoomState;
import com.drawguess.backend.room.state.RoundState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * Relays drawing strokes from the current drawer to everyone else watching
 * the room. Phase 2 let any room member draw, since there was no turn
 * concept yet; now that GameService/RoundState own whose turn it is, a
 * stroke is only relayed if the sender is both a room member AND the
 * room's current drawer while it's actually in DRAWING -- everyone else's
 * strokes are silently dropped rather than trusted.
 *
 * Every relayed stroke is also appended to RoomState's stroke history
 * (cleared at the start of each round by GameService), which is what lets a
 * client who reconnects mid-round replay the canvas instead of seeing it
 * blank -- see RoomResponse.strokeHistory and GamePage's replay effect.
 *
 * A @MessageMapping method returns void here (not @SendTo) because the
 * broadcast destination -- "/topic/room/{roomId}/canvas" -- depends on the
 * roomId path variable; @SendTo only supports a static destination string.
 */
@Controller
public class CanvasController {

    private static final Logger log = LoggerFactory.getLogger(CanvasController.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final RoomRegistry roomRegistry;

    public CanvasController(SimpMessagingTemplate messagingTemplate, RoomRegistry roomRegistry) {
        this.messagingTemplate = messagingTemplate;
        this.roomRegistry = roomRegistry;
    }

    @MessageMapping("/room/{roomId}/stroke")
    public void handleStroke(@DestinationVariable Long roomId, StrokeEvent event, Principal principal) {
        RoomState state = roomRegistry.find(roomId).orElse(null);

        if (state == null || !state.hasPlayerWithUsername(principal.getName())) {
            log.warn("Dropping stroke for room {} from '{}': not a member of a known room",
                    roomId, principal.getName());
            return;
        }

        RoundState round = state.getCurrentRound();
        boolean isCurrentDrawer = state.getStatus() == RoomStatus.DRAWING
                && round != null
                && round.getDrawerUsername().equals(principal.getName());

        if (!isCurrentDrawer) {
            log.debug("Dropping stroke from '{}' in room {}: not the current drawer", principal.getName(), roomId);
            return;
        }

        state.appendStroke(event);
        messagingTemplate.convertAndSend("/topic/room/" + roomId + "/canvas", event);
    }
}
