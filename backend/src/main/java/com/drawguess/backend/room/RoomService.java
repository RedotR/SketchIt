package com.drawguess.backend.room;

import com.drawguess.backend.room.dto.RoomResponse;
import com.drawguess.backend.room.state.PlayerInfo;
import com.drawguess.backend.room.state.RoomRegistry;
import com.drawguess.backend.room.state.RoomState;
import com.drawguess.backend.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final RoomRegistry roomRegistry;
    private final RoomCodeGenerator codeGenerator;
    private final RoomBroadcaster roomBroadcaster;

    @Value("${app.room.max-players}")
    private int maxPlayers;

    public RoomService(
            RoomRepository roomRepository,
            RoomRegistry roomRegistry,
            RoomCodeGenerator codeGenerator,
            RoomBroadcaster roomBroadcaster) {
        this.roomRepository = roomRepository;
        this.roomRegistry = roomRegistry;
        this.codeGenerator = codeGenerator;
        this.roomBroadcaster = roomBroadcaster;
    }

    @Transactional
    public RoomResponse createRoom(User host) {
        Room room = new Room(generateUniqueCode());
        room = roomRepository.save(room);

        RoomState state = new RoomState(room.getId(), room.getCode(), host.getId());
        state.addPlayerIfRoom(new PlayerInfo(host.getId(), host.getUsername()), maxPlayers);
        roomRegistry.put(state);

        return RoomResponse.from(state, maxPlayers);
    }

    /**
     * Lobby listing. Deliberately reads from the in-memory registry, not the
     * `rooms` table: a room row can outlive the process that created it
     * (e.g. after a restart), and a "waiting room" only means something to
     * players while it's live in memory -- match history (rounds/guesses)
     * is durable across restarts, but the live room roster/lobby isn't.
     * Restart => lobby empties out; that's an accepted tradeoff, not a bug.
     */
    public List<RoomResponse> listWaitingRooms() {
        return roomRegistry.all().stream()
                .filter(state -> state.getStatus() == RoomStatus.WAITING)
                .sorted(Comparator.comparing(RoomState::getRoomId))
                .map(state -> RoomResponse.from(state, maxPlayers))
                .toList();
    }

    @Transactional(readOnly = true)
    public RoomResponse joinRoom(Long roomId, User user) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new RoomNotFoundException(roomId));

        RoomState state = roomRegistry.find(roomId)
                .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (state.getStatus() != RoomStatus.WAITING) {
            throw new RoomNotJoinableException(roomId, state.getStatus());
        }

        boolean joined = state.addPlayerIfRoom(new PlayerInfo(user.getId(), user.getUsername()), maxPlayers);
        if (!joined) {
            throw new RoomFullException(roomId, maxPlayers);
        }

        // Players already sitting on the GamePage waiting for the host to
        // start need to see a new joiner appear without refreshing -- reuse
        // the scores topic rather than inventing a lobby-roster-only one.
        roomBroadcaster.broadcastScores(state);

        return RoomResponse.from(state, maxPlayers);
    }

    /**
     * Current snapshot of one room, including its in-progress stroke history
     * -- used both by a hard-refreshed GamePage (no router state to fall
     * back on) and, harmlessly, by any authenticated user who navigates
     * straight to a room URL without having joined it first (read-only;
     * they still can't guess or draw, since GameService/CanvasController
     * check actual room membership independently).
     */
    public RoomResponse getRoomById(Long roomId) {
        RoomState state = roomRegistry.find(roomId)
                .orElseThrow(() -> new RoomNotFoundException(roomId));
        return RoomResponse.from(state, maxPlayers);
    }

    private String generateUniqueCode() {
        String code;
        int attempts = 0;
        do {
            code = codeGenerator.generate();
            attempts++;
        } while (roomRepository.existsByCode(code) && attempts < 10);
        return code;
    }
}
