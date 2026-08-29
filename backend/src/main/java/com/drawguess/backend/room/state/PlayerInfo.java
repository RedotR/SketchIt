package com.drawguess.backend.room.state;

/**
 * A player currently connected to a room. Lives only in memory (RoomState) --
 * there is no room_players table in Postgres. Score is mutable across a game
 * so it's a plain field behind RoomState's lock rather than part of an
 * immutable record.
 */
public class PlayerInfo {

    private final Long userId;
    private final String username;
    private volatile int score;

    public PlayerInfo(Long userId, String username) {
        this.userId = userId;
        this.username = username;
        this.score = 0;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public int getScore() {
        return score;
    }

    public void addScore(int points) {
        this.score += points;
    }
}
