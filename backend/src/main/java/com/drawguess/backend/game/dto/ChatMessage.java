package com.drawguess.backend.game.dto;

import java.time.Instant;

/**
 * Broadcast on /topic/room/{roomId}/chat. Doubles as both the guess box and
 * the room's chat feed, matching skribbl.io convention: a wrong guess shows
 * up as an ordinary chat line (CHAT) so everyone can see what's been tried;
 * a right one is announced (CORRECT) WITHOUT the guessed text, so players
 * who haven't solved it yet can't read the answer off the chat log.
 */
public record ChatMessage(ChatMessageType type, String username, String text, Instant sentAt) {

    public enum ChatMessageType {
        CHAT, CORRECT, SYSTEM
    }

    public static ChatMessage chat(String username, String text) {
        return new ChatMessage(ChatMessageType.CHAT, username, text, Instant.now());
    }

    public static ChatMessage correctGuess(String username) {
        return new ChatMessage(ChatMessageType.CORRECT, username, null, Instant.now());
    }

    public static ChatMessage system(String text) {
        return new ChatMessage(ChatMessageType.SYSTEM, null, text, Instant.now());
    }
}
