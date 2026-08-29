package com.drawguess.backend.game;

/**
 * Case-insensitive, trimmed guess matching with a small typo allowance
 * (edit distance <= 1) for words long enough that a 1-character slip can't
 * accidentally land on a different real word (e.g. "cat"/"cot"/"car" are all
 * one edit apart -- fuzzy-matching a 3-letter word would just guess wrong
 * for people, so it's exact-match only below 4 characters).
 */
public final class GuessMatcher {

    private static final int MIN_LENGTH_FOR_FUZZY_MATCH = 4;
    private static final int MAX_EDIT_DISTANCE = 1;

    private GuessMatcher() {
    }

    public static boolean matches(String guess, String word) {
        String normalizedGuess = guess.trim().toLowerCase();
        String normalizedWord = word.trim().toLowerCase();

        if (normalizedGuess.equals(normalizedWord)) {
            return true;
        }
        if (normalizedWord.length() < MIN_LENGTH_FOR_FUZZY_MATCH) {
            return false;
        }
        return levenshtein(normalizedGuess, normalizedWord) <= MAX_EDIT_DISTANCE;
    }

    // Classic O(n*m) edit-distance table. Word list entries are short
    // (well under 20 chars), so this is negligible cost per guess.
    static int levenshtein(String a, String b) {
        int[][] dp = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) dp[i][0] = i;
        for (int j = 0; j <= b.length(); j++) dp[0][j] = j;

        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int substitutionCost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + substitutionCost);
            }
        }
        return dp[a.length()][b.length()];
    }
}
