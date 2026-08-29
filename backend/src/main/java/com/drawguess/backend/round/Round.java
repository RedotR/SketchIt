package com.drawguess.backend.round;

import com.drawguess.backend.room.Room;
import com.drawguess.backend.user.User;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * A historical record of one drawer's turn, written once the round ends.
 * This is what match history (Phase 4) is built from -- it is NOT the live
 * source of truth while a round is in progress (RoomState is).
 */
@Entity
@Table(name = "rounds")
public class Round {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drawer_id", nullable = false)
    private User drawer;

    @Column(nullable = false, length = 50)
    private String word;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    protected Round() {
    }

    public Round(Room room, User drawer, String word, Instant startedAt) {
        this.room = room;
        this.drawer = drawer;
        this.word = word;
        this.startedAt = startedAt;
    }

    public void markEnded(Instant endedAt) {
        this.endedAt = endedAt;
    }

    public Long getId() {
        return id;
    }

    public Room getRoom() {
        return room;
    }

    public User getDrawer() {
        return drawer;
    }

    public String getWord() {
        return word;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }
}
