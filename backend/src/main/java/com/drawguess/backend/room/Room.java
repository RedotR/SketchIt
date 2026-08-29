package com.drawguess.backend.room;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Persisted room metadata only: a stable id/code and its lifecycle status.
 *
 * Deliberately NOT stored here: current players, scores, current drawer, the
 * active word, in-progress strokes, or the round timer. Those are all live,
 * fast-changing, per-room state that every connected client needs read on
 * every tick -- a poor fit for a relational round-trip. That state lives in
 * RoomState, held in a ConcurrentHashMap<Long roomId, RoomState> inside
 * RoomRegistry (added in Phase 2/3). If this app needed to run on more than
 * one server instance, that same RoomState map is exactly what would move
 * into Redis (e.g. a hash per room id) so any instance could serve any room --
 * the REST/entity layer here wouldn't need to change at all.
 */
@Entity
@Table(name = "rooms", uniqueConstraints = @UniqueConstraint(columnNames = "code"))
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Short human-typeable code players use to join, e.g. "K7QX2P". */
    @Column(nullable = false, unique = true, length = 8)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoomStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Room() {
    }

    public Room(String code) {
        this.code = code;
        this.status = RoomStatus.WAITING;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public void setStatus(RoomStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
