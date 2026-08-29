package com.drawguess.backend.room;

import com.drawguess.backend.common.exception.ApiException;
import org.springframework.http.HttpStatus;

public class RoomNotJoinableException extends ApiException {
    public RoomNotJoinableException(Long roomId, RoomStatus status) {
        super(HttpStatus.CONFLICT, "Room " + roomId + " is not joinable (status " + status + ")");
    }
}
