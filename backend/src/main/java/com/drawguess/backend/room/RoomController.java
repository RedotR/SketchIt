package com.drawguess.backend.room;

import com.drawguess.backend.round.MatchHistoryQueryService;
import com.drawguess.backend.round.dto.RoundHistoryDto;
import com.drawguess.backend.room.dto.RoomResponse;
import com.drawguess.backend.user.User;
import com.drawguess.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;
    private final UserRepository userRepository;
    private final MatchHistoryQueryService matchHistoryQueryService;

    public RoomController(
            RoomService roomService,
            UserRepository userRepository,
            MatchHistoryQueryService matchHistoryQueryService) {
        this.roomService = roomService;
        this.userRepository = userRepository;
        this.matchHistoryQueryService = matchHistoryQueryService;
    }

    @PostMapping
    public ResponseEntity<RoomResponse> createRoom(@AuthenticationPrincipal UserDetails principal) {
        User host = resolveUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.createRoom(host));
    }

    @GetMapping
    public ResponseEntity<List<RoomResponse>> listRooms() {
        return ResponseEntity.ok(roomService.listWaitingRooms());
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<RoomResponse> joinRoom(
            @PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(roomService.joinRoom(id, user));
    }

    /**
     * Not in the original endpoint list -- added so a hard-refreshed
     * GamePage (which otherwise only has the room snapshot React Router
     * handed it on navigation) can re-fetch current status, roster, and the
     * in-progress stroke history instead of bouncing back to the lobby.
     */
    @GetMapping("/{id}")
    public ResponseEntity<RoomResponse> getRoom(@PathVariable Long id) {
        return ResponseEntity.ok(roomService.getRoomById(id));
    }

    /**
     * Also not in the original endpoint list -- exposes the match history
     * (rounds/guesses) Phase 4 started persisting, so it's demonstrable
     * rather than a write-only table nobody ever reads back.
     */
    @GetMapping("/{id}/history")
    public ResponseEntity<List<RoundHistoryDto>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(matchHistoryQueryService.getHistoryForRoom(id));
    }

    /**
     * JwtAuthenticationFilter only puts a lightweight Spring Security
     * UserDetails on the SecurityContext (username + password hash) -- it
     * doesn't do a DB round trip on every request. Controllers that need the
     * full User entity (e.g. its id) resolve it here, once, on demand.
     */
    private User resolveUser(UserDetails principal) {
        return userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new IllegalStateException("Authenticated user vanished: " + principal.getUsername()));
    }
}
