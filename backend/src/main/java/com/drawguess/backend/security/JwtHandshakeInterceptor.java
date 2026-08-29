package com.drawguess.backend.security;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.Optional;

/**
 * Authenticates the SockJS/STOMP handshake. Browsers can't attach custom
 * headers to a SockJS handshake request (it isn't always a plain XHR the
 * client controls), so the client instead passes the JWT as a query param:
 * `/ws?token=<jwt>`. We validate it here, before the socket is even
 * upgraded, and stash the username in the session attributes map so
 * JwtHandshakeHandler can turn it into a Principal right after.
 *
 * Rejecting here (returning false) sends a plain 401/handshake failure --
 * no socket is ever opened for an invalid/missing token.
 */
@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    public static final String USERNAME_ATTRIBUTE = "username";

    private final JwtService jwtService;

    public JwtHandshakeInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {

        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        String token = servletRequest.getServletRequest().getParameter("token");
        Optional<String> username = (token != null && jwtService.isValid(token))
                ? jwtService.extractUsername(token)
                : Optional.empty();

        if (username.isEmpty()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        attributes.put(USERNAME_ATTRIBUTE, username.get());
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            @Nullable Exception exception) {
        // no-op
    }
}
