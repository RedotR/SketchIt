package com.drawguess.backend.auth;

import com.drawguess.backend.common.exception.ApiException;
import org.springframework.http.HttpStatus;

public class UsernameTakenException extends ApiException {
    public UsernameTakenException(String username) {
        super(HttpStatus.CONFLICT, "Username '" + username + "' is already taken");
    }
}
