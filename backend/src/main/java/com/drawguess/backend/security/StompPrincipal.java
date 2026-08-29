package com.drawguess.backend.security;

import java.security.Principal;

/**
 * Minimal Principal wrapping the authenticated username. Attached to a
 * client's STOMP session by JwtHandshakeHandler so every @MessageMapping
 * handler can call `principal.getName()` to know *authoritatively* who sent
 * a message -- the client never gets to just claim a playerId in the payload.
 */
public class StompPrincipal implements Principal {

    private final String name;

    public StompPrincipal(String name) {
        this.name = name;
    }

    @Override
    public String getName() {
        return name;
    }
}
