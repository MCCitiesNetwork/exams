package com.minecraftcitiesnetwork.exams.api;

/** How an attempt ended. Only {@link #PASSED} grants rewards; every other outcome starts a retake cooldown. */
public enum AttemptOutcome {
    PASSED,
    FAILED,
    /** The exam's time limit ran out. */
    TIMED_OUT,
    /** The player cancelled with {@code /exams cancel}, or the exam changed while the server was down. */
    CANCELLED,
    /** The player left and did not come back within the grace time. */
    ABANDONED;

    /** Whether the attempt was marked: a pass, a fail or a timeout. Only these count toward a best score. */
    public boolean scored() {
        return this == PASSED || this == FAILED || this == TIMED_OUT;
    }
}
