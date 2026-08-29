package com.drawguess.backend.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwtService =
            new JwtService("unit-test-secret-key-please-be-32-bytes-long", 1000 * 60 * 60);

    @Test
    void generatesTokenThatValidatesAndRoundTripsUsername() {
        String token = jwtService.generateToken("alice", 42L);

        assertThat(jwtService.isValid(token)).isTrue();
        assertThat(jwtService.extractUsername(token)).contains("alice");
    }

    @Test
    void rejectsGarbageToken() {
        assertThat(jwtService.isValid("not-a-real-token")).isFalse();
        assertThat(jwtService.extractUsername("not-a-real-token")).isEmpty();
    }

    @Test
    void rejectsExpiredToken() throws InterruptedException {
        JwtService shortLived = new JwtService("unit-test-secret-key-please-be-32-bytes-long", 1);
        String token = shortLived.generateToken("bob", 7L);

        Thread.sleep(10);

        assertThat(shortLived.isValid(token)).isFalse();
    }
}
