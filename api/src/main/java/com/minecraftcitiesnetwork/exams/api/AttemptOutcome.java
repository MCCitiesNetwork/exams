package com.minecraftcitiesnetwork.exams.api;

/** How an attempt ended. Only {@link #PASSED} grants rewards; every other outcome starts a retake cooldown. */
public enum AttemptOutcome {
    PASSED,
    FAILED,
    /** The exam's time limit ran out. */
    TIMED_OUT,
    /** The player cancelled with {@code /exams cancel}. */
    CANCELLED,
    /** The player left and did not come back in time, or the server stopped. */
    ABANDONED
}
