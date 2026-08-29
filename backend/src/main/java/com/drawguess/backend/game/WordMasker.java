package com.drawguess.backend.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Turns a word into the underscore hint shown to non-drawers, e.g.
 * "elephant" -> "_ _ _ _ _ _ _ _" early in the round, revealing a couple of
 * letters as time runs out. A pure function: given the same word and elapsed
 * fraction it always returns the same mask, so RoundState doesn't need to
 * store which letters were revealed -- GameService just recomputes it from
 * the round's phase deadline on every broadcast.
 */
public final class WordMasker {

    private WordMasker() {
    }

    public static String mask(String word, double elapsedFraction) {
        int maxReveals = Math.max(0, (word.length() - 1) / 2); // never reveal more than half
        int revealCount = elapsedFraction >= 0.75 ? Math.min(2, maxReveals)
                : elapsedFraction >= 0.5 ? Math.min(1, maxReveals)
                : 0;

        Set<Integer> revealed = revealCount == 0 ? Set.of() : revealedPositions(word, revealCount);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            if (i > 0) sb.append(' ');
            char c = word.charAt(i);
            sb.append(!Character.isLetter(c) || revealed.contains(i) ? c : '_');
        }
        return sb.toString();
    }

    // Seeded by the word itself (String.hashCode() is specified to be
    // stable across JVMs/runs) so the same word always reveals the same
    // positions first -- no need to persist a reveal order anywhere.
    private static Set<Integer> revealedPositions(String word, int count) {
        List<Integer> letterPositions = new ArrayList<>();
        for (int i = 0; i < word.length(); i++) {
            if (Character.isLetter(word.charAt(i))) letterPositions.add(i);
        }
        Collections.shuffle(letterPositions, new Random(word.hashCode()));
        return new HashSet<>(letterPositions.subList(0, Math.min(count, letterPositions.size())));
    }
}
