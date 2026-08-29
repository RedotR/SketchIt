package com.drawguess.backend.room;

import com.drawguess.backend.common.exception.ApiException;
import org.springframework.http.HttpStatus;

public class RoomNotFoundException extends ApiException {
    public RoomNotFoundException(Long roomId) {
        super(HttpStatus.NOT_FOUND, "No room with id " + roomId);
    }

    public RoomNotFoundException(String code) {
        super(HttpStatus.NOT_FOUND, "No room with code " + code);
    }
}
