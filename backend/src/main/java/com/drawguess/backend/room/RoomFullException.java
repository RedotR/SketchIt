package com.drawguess.backend.room;

import com.drawguess.backend.common.exception.ApiException;
import org.springframework.http.HttpStatus;

public class RoomFullException extends ApiException {
    public RoomFullException(Long roomId, int maxPlayers) {
        super(HttpStatus.CONFLICT, "Room " + roomId + " is full (max " + maxPlayers + " players)");
    }
}
