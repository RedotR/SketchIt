package com.drawguess.backend.auth;

import com.drawguess.backend.auth.dto.AuthResponse;
import com.drawguess.backend.auth.dto.LoginRequest;
import com.drawguess.backend.auth.dto.RegisterRequest;
import com.drawguess.backend.room.dto.RoomResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end over real HTTP: register -> login -> create a room -> a second
 * user sees it in the lobby and joins it. Exercises the full request path --
 * DTO validation, JwtAuthenticationFilter, SecurityConfig's authorization
 * rules, and RoomService/RoomRegistry together -- rather than any one layer
 * in isolation.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void registerRejectsDuplicateUsername() {
        String username = uniqueUsername("dupe");
        RegisterRequest request = new RegisterRequest(username, "password123");

        ResponseEntity<AuthResponse> first = restTemplate.postForEntity("/api/auth/register", request, AuthResponse.class);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> second = restTemplate.postForEntity("/api/auth/register", request, String.class);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void roomEndpointsRequireAuthentication() {
        ResponseEntity<String> response = restTemplate.postForEntity("/api/rooms", null, String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void fullFlow_registerLoginCreateRoomJoin() {
        String hostUsername = uniqueUsername("host");
        String guestUsername = uniqueUsername("guest");

        String hostToken = registerAndLogin(hostUsername);
        String guestToken = registerAndLogin(guestUsername);

        // Host creates a room.
        ResponseEntity<RoomResponse> createResponse = restTemplate.exchange(
                "/api/rooms", HttpMethod.POST, authedRequest(hostToken, null), RoomResponse.class);
        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        RoomResponse room = createResponse.getBody();
        assertThat(room).isNotNull();
        assertThat(room.playerCount()).isEqualTo(1);
        assertThat(room.code()).hasSize(6);

        // Guest sees it in the lobby.
        ResponseEntity<RoomResponse[]> lobbyResponse = restTemplate.exchange(
                "/api/rooms", HttpMethod.GET, authedRequest(guestToken, null), RoomResponse[].class);
        assertThat(lobbyResponse.getBody()).extracting(RoomResponse::id).contains(room.id());

        // Guest joins.
        ResponseEntity<RoomResponse> joinResponse = restTemplate.exchange(
                "/api/rooms/" + room.id() + "/join", HttpMethod.POST, authedRequest(guestToken, null), RoomResponse.class);
        assertThat(joinResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(joinResponse.getBody().playerCount()).isEqualTo(2);
    }

    /** Keeps generated usernames within RegisterRequest's 20-char limit. */
    private String uniqueUsername(String prefix) {
        return prefix + "_" + (System.nanoTime() % 100_000);
    }

    private String registerAndLogin(String username) {
        RegisterRequest registerRequest = new RegisterRequest(username, "password123");
        restTemplate.postForEntity("/api/auth/register", registerRequest, AuthResponse.class);

        ResponseEntity<AuthResponse> loginResponse = restTemplate.postForEntity(
                "/api/auth/login", new LoginRequest(username, "password123"), AuthResponse.class);
        assertThat(loginResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        return loginResponse.getBody().token();
    }

    private <T> HttpEntity<T> authedRequest(String token, T body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(body, headers);
    }
}
