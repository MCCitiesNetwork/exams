package com.minecraftcitiesnetwork.exams.core.exam;

import java.util.OptionalInt;

/** The letters players use for answers: A for the first shown answer, up to Z. */
public final class AnswerLetters {

    /** The most answers a question can have, one per letter. */
    public static final int MAX_ANSWERS = 26;

    private AnswerLetters() {
    }

    public static char letter(int index) {
        if (index < 0 || index >= MAX_ANSWERS) {
            throw new IllegalArgumentException("No letter for answer " + index);
        }
        return (char) ('A' + index);
    }

    /** @return the answer index for a letter, ignoring case, or empty for anything but A to Z */
    public static OptionalInt index(char letter) {
        char upper = Character.toUpperCase(letter);
        if (upper < 'A' || upper > 'Z') {
            return OptionalInt.empty();
        }
        return OptionalInt.of(upper - 'A');
    }
}
