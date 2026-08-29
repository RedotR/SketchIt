package com.drawguess.backend.security;

import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;

/**
 * Turns the username that JwtHandshakeInterceptor already validated and
 * stashed in the handshake attributes into the Principal Spring attaches to
 * the resulting STOMP session.
 */
@Component
public class JwtHandshakeHandler extends DefaultHandshakeHandler {

    @Override
    protected @Nullable Principal determineUser(
            org.springframework.http.server.ServerHttpRequest request,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {

        Object username = attributes.get(JwtHandshakeInterceptor.USERNAME_ATTRIBUTE);
        return username != null ? new StompPrincipal(username.toString()) : null;
    }
}
