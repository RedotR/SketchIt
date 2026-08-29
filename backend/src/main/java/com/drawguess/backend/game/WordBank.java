package com.drawguess.backend.game;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A fixed in-memory word list. Good enough for a portfolio project; a real
 * product would swap this for categories/difficulty tiers loaded from a DB
 * or config file -- the interface (pickOptions) wouldn't need to change.
 */
@Component
public class WordBank {

    private static final List<String> WORDS = List.of(
            "apple", "banana", "guitar", "elephant", "bicycle", "rainbow", "castle", "dragon",
            "computer", "umbrella", "volcano", "penguin", "rocket", "sandwich", "telephone",
            "mountain", "dolphin", "butterfly", "campfire", "skateboard", "lighthouse", "pyramid",
            "octopus", "snowman", "waterfall", "kangaroo", "helicopter", "spaghetti", "trumpet",
            "cactus", "compass", "jellyfish", "windmill", "backpack", "scissors", "telescope",
            "avocado", "hammer", "igloo", "jacket", "kite", "lantern", "mirror", "necklace",
            "orange", "pillow", "quilt", "robot", "saddle", "tractor", "unicorn", "violin",
            "wizard", "xylophone", "yacht", "zebra", "anchor", "balloon", "candle", "diamond"
    );

    private final SecureRandom random = new SecureRandom();

    /** Returns `count` distinct words, chosen without replacement. */
    public List<String> pickOptions(int count) {
        List<String> shuffled = new ArrayList<>(WORDS);
        Collections.shuffle(shuffled, random);
        return List.copyOf(shuffled.subList(0, Math.min(count, shuffled.size())));
    }
}
