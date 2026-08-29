package com.drawguess.backend.room.state;

import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds every active room's live state, keyed by room id.
 *
 * *** This is the piece that would move to Redis first if this app needed to
 * run on more than one server instance. *** A ConcurrentHashMap only gives
 * consistency within a single JVM -- fine for one instance, but a second
 * instance would have its own, disagreeing map. The fix would be a Redis
 * Hash per room (e.g. key "room:{id}") holding the same fields RoomState
 * holds now, with joins/leaves as atomic Redis operations (HSET/SADD) instead
 * of synchronized Java methods. Callers here only ever go through get/put/
 * remove by roomId, so that swap is isolated to this one class -- RoomService
 * and the WebSocket handlers wouldn't need to change.
 */
@Component
public class RoomRegistry {

    private final ConcurrentHashMap<Long, RoomState> rooms = new ConcurrentHashMap<>();

    public void put(RoomState state) {
        rooms.put(state.getRoomId(), state);
    }

    public Optional<RoomState> find(Long roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    public void remove(Long roomId) {
        rooms.remove(roomId);
    }

    public java.util.Collection<RoomState> all() {
        return rooms.values();
    }
}
