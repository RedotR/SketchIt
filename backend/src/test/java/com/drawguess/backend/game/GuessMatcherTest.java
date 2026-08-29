package com.drawguess.backend.game;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GuessMatcherTest {

    @Test
    void matchesExactly() {
        assertThat(GuessMatcher.matches("elephant", "elephant")).isTrue();
    }

    @Test
    void isCaseInsensitiveAndTrimmed() {
        assertThat(GuessMatcher.matches("  ELEPHANT  ", "elephant")).isTrue();
    }

    @Test
    void rejectsUnrelatedWords() {
        assertThat(GuessMatcher.matches("banana", "elephant")).isFalse();
    }

    @Test
    void acceptsATypoOneEditAwayForLongEnoughWords() {
        assertThat(GuessMatcher.matches("elephnt", "elephant")).isTrue(); // missing 'a'
        assertThat(GuessMatcher.matches("dragen", "dragon")).isTrue(); // substituted letter
    }

    @Test
    void rejectsTwoOrMoreEdits() {
        assertThat(GuessMatcher.matches("elefnt", "elephant")).isFalse();
    }

    @Test
    void doesNotFuzzyMatchShortWords() {
        // "cat" is one edit from "cot", "car", "hat" -- fuzzy matching here
        // would just accept wrong words, so short words require an exact match.
        assertThat(GuessMatcher.matches("cot", "cat")).isFalse();
    }
}
