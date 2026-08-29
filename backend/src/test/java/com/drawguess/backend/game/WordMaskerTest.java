package com.drawguess.backend.game;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WordMaskerTest {

    @Test
    void fullyMasksAtRoundStart() {
        assertThat(WordMasker.mask("elephant", 0.0)).isEqualTo("_ _ _ _ _ _ _ _");
    }

    @Test
    void revealsALetterPastTheHalfwayPoint() {
        String mask = WordMasker.mask("elephant", 0.6);
        long revealedLetters = mask.chars().filter(Character::isLetter).count();
        assertThat(revealedLetters).isEqualTo(1);
    }

    @Test
    void revealsTwoLettersPastThreeQuarters() {
        String mask = WordMasker.mask("elephant", 0.9);
        long revealedLetters = mask.chars().filter(Character::isLetter).count();
        assertThat(revealedLetters).isEqualTo(2);
    }

    @Test
    void neverRevealsMoreThanHalfTheWord() {
        String mask = WordMasker.mask("cat", 0.99); // 3 letters -> maxReveals = 1
        long revealedLetters = mask.chars().filter(Character::isLetter).count();
        assertThat(revealedLetters).isLessThanOrEqualTo(1);
    }

    @Test
    void isDeterministicForTheSameWordAndFraction() {
        assertThat(WordMasker.mask("dragon", 0.6)).isEqualTo(WordMasker.mask("dragon", 0.6));
    }

    @Test
    void preservesLengthAsUnderscoreCount() {
        String mask = WordMasker.mask("cat", 0.0);
        assertThat(mask).isEqualTo("_ _ _");
    }
}
