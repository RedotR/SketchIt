package com.drawguess.backend.room;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Generates short join codes. Excludes visually-ambiguous characters
 * (0/O, 1/I) since these are typed by hand by a second player.
 */
@Component
public class RoomCodeGenerator {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    public String generate() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
