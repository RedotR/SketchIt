package com.drawguess.backend.game.dto;

import java.util.List;

/**
 * Server -> drawer only, via convertAndSendToUser to /user/queue/wordOptions.
 * This is deliberately NOT one of the /topic/room/{id}/* broadcasts -- the
 * three offered words must never reach non-drawers, or they'd trivially know
 * the answer before the drawer even starts drawing.
 */
public record WordOptionsMessage(List<String> options) {
}
