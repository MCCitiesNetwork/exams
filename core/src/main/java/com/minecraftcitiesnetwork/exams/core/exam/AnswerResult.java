package com.minecraftcitiesnetwork.exams.core.exam;

/** What came of an answer. */
public sealed interface AnswerResult {

    /** Recorded; another question follows. */
    record Accepted() implements AnswerResult {
    }

    /** Recorded, and it was the last question. */
    record Finished() implements AnswerResult {
    }

    /**
     * Given for a question other than the current one, for example from a dialog left open after
     * the player moved on. Ignored.
     */
    record StaleQuestion() implements AnswerResult {
    }

    /** No answer at that position. Ignored. */
    record NoSuchAnswer() implements AnswerResult {
    }
}
