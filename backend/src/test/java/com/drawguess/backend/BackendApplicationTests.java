package com.drawguess.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Verifies the whole context wires up: JPA entities map cleanly, the
 * security filter chain builds, and WebSocketConfig's beans construct
 * without a real Postgres/broker present (see application-test.yml).
 */
@SpringBootTest
@ActiveProfiles("test")
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
