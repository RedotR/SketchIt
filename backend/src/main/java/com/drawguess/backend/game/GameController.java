package com.drawguess.backend.game;

import com.drawguess.backend.game.dto.ChooseWordMessage;
import com.drawguess.backend.game.dto.ErrorMessage;
import com.drawguess.backend.game.dto.GuessMessage;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * The three player-triggered game actions. Not in the original WEBSOCKET
 * endpoint list (which only names chooseWord/guess plus the stroke
 * endpoint): "start" was added because WAITING -> CHOOSING_WORD has to be
 * triggered by *someone* -- the host clicking "Start game" -- rather than
 * happening automatically, so players can wait for friends to join first.
 */
@Controller
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @MessageMapping("/room/{roomId}/start")
    public void start(@DestinationVariable Long roomId, Principal principal) {
        gameService.startGame(roomId, principal.getName());
    }

    @MessageMapping("/room/{roomId}/chooseWord")
    public void chooseWord(@DestinationVariable Long roomId, ChooseWordMessage message, Principal principal) {
        gameService.chooseWord(roomId, principal.getName(), message.word());
    }

    @MessageMapping("/room/{roomId}/guess")
    public void guess(@DestinationVariable Long roomId, GuessMessage message, Principal principal) {
        gameService.submitGuess(roomId, principal.getName(), message.text());
    }

    /**
     * Routed only to the sender via Spring's user-destination convention
     * (/user/queue/errors -> that principal's private queue), not broadcast
     * to the room -- an invalid action is only actionable feedback for
     * whoever sent it.
     */
    @MessageExceptionHandler(GameActionException.class)
    @SendToUser("/queue/errors")
    public ErrorMessage handleGameActionException(GameActionException ex) {
        return new ErrorMessage(ex.getMessage());
    }
}
