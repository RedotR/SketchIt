package com.drawguess.backend.guess;

import com.drawguess.backend.round.Round;
import com.drawguess.backend.user.User;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * A persisted record of one chat/guess message evaluated against the round's
 * word. Correct guesses drive scoring; incorrect ones are kept too so match
 * history can show the full guess feed, not just the winning ones.
 */
@Entity
@Table(name = "guesses")
public class Guess {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private Round round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private User player;

    @Column(name = "guessed_at", nullable = false)
    private Instant guessedAt;

    @Column(name = "was_correct", nullable = false)
    private boolean wasCorrect;

    @Column(name = "points_awarded", nullable = false)
    private int pointsAwarded;

    protected Guess() {
    }

    public Guess(Round round, User player, Instant guessedAt, boolean wasCorrect, int pointsAwarded) {
        this.round = round;
        this.player = player;
        this.guessedAt = guessedAt;
        this.wasCorrect = wasCorrect;
        this.pointsAwarded = pointsAwarded;
    }

    public Long getId() {
        return id;
    }

    public Round getRound() {
        return round;
    }

    public User getPlayer() {
        return player;
    }

    public Instant getGuessedAt() {
        return guessedAt;
    }

    public boolean isWasCorrect() {
        return wasCorrect;
    }

    public int getPointsAwarded() {
        return pointsAwarded;
    }
}
