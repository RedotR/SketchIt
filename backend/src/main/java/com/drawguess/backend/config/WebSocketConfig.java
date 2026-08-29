package com.drawguess.backend.config;

import com.drawguess.backend.security.JwtHandshakeHandler;
import com.drawguess.backend.security.JwtHandshakeInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP-over-WebSocket wiring.
 *
 * - Clients SEND to destinations under "/app/**" (routed to @MessageMapping
 *   handlers, added in Phase 2/3 -- e.g. /app/room/{id}/stroke).
 * - The server BROADCASTS on "/topic/**" via the simple in-memory broker
 *   (e.g. /topic/room/{id}/canvas). "Simple" broker = messages are relayed
 *   in-process; it does not persist or fan out across server instances. A
 *   multi-instance deployment would swap this for a STOMP broker relay
 *   (e.g. RabbitMQ) -- same destination scheme, no client changes needed.
 * - "/queue/**" is also enabled on the broker: Spring's convertAndSendToUser
 *   (Phase 3's private /user/queue/wordOptions and /user/queue/errors)
 *   rewrites those destinations to a session-specific "/queue/..." name
 *   under the hood. Without "/queue" registered here too, the broker
 *   silently drops every private message -- it only routes destinations
 *   under a prefix it's been told to manage.
 * - "/ws" is the single SockJS endpoint clients connect to; SockJS gives us
 *   an automatic fallback (long-polling etc.) for environments where a raw
 *   WebSocket is blocked.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtHandshakeInterceptor jwtHandshakeInterceptor;
    private final JwtHandshakeHandler jwtHandshakeHandler;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    public WebSocketConfig(JwtHandshakeInterceptor jwtHandshakeInterceptor, JwtHandshakeHandler jwtHandshakeHandler) {
        this.jwtHandshakeInterceptor = jwtHandshakeInterceptor;
        this.jwtHandshakeHandler = jwtHandshakeHandler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins(allowedOrigins.split(","))
                .addInterceptors(jwtHandshakeInterceptor)
                .setHandshakeHandler(jwtHandshakeHandler)
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes("/app");
        registry.enableSimpleBroker("/topic", "/queue");
    }
}
