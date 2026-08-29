package com.drawguess.backend.game;

import com.drawguess.backend.room.state.RoomRegistry;
import com.drawguess.backend.room.state.RoomState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The server-owned clock the design calls for: once a second, every active
 * room gets ticked, and GameService decides from there whether anything
 * times out (word-choice deadline, drawing deadline, round-end display).
 * One shared @Scheduled task rather than a per-room Timer/ScheduledFuture --
 * simpler to reason about, and a handful of rooms ticking on one thread is
 * nowhere near enough work to need more.
 */
@Component
public class GameScheduler {

    private static final Logger log = LoggerFactory.getLogger(GameScheduler.class);

    private final RoomRegistry roomRegistry;
    private final GameService gameService;

    public GameScheduler(RoomRegistry roomRegistry, GameService gameService) {
        this.roomRegistry = roomRegistry;
        this.gameService = gameService;
    }

    @Scheduled(fixedRate = 1000)
    public void tick() {
        for (RoomState state : roomRegistry.all()) {
            try {
                gameService.tick(state);
            } catch (Exception e) {
                // One room's bug shouldn't take down the timer for every
                // other room sharing this scheduled task.
                log.error("Error ticking room {}", state.getRoomId(), e);
            }
        }
    }
}
