package com.minecraftcitiesnetwork.exams.api;

/** How an attempt ended. Only {@link #PASSED} grants rewards; {@link #startsCooldown} says which start a retake cooldown. */
public enum AttemptOutcome {
    PASSED,
    FAILED,
    /** The exam's time limit ran out. */
    TIMED_OUT,
    /** The player cancelled with {@code /exams cancel}. */
    CANCELLED,
    /** The player left and did not come back within the grace time. */
    ABANDONED,
    /**
     * The exam changed or went while the server was down, so an attempt left open could not carry on.
     * The fee is refunded and no cooldown starts: none of it was the player's doing.
     */
    EXAM_CHANGED;

    /** Whether the attempt was marked: a pass, a fail or a timeout. Only these count toward a best score. */
    public boolean scored() {
        return this == PASSED || this == FAILED || this == TIMED_OUT;
    }

    /**
     * Whether the exam's retake cooldown runs from this ending. Cancelling and leaving start it too:
     * otherwise they would be a free look at the questions.
     */
    public boolean startsCooldown() {
        return this != PASSED && this != EXAM_CHANGED;
    }
}
