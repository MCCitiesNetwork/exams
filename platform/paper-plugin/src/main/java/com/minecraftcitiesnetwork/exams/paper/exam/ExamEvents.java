package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import org.jetbrains.annotations.NotNull;

/** Fires the API's attempt events. Called on the main thread. */
public interface ExamEvents {

    /** @return false when a listener cancelled the attempt, or the player is offline */
    boolean commence(@NotNull Attempt attempt);

    /** Fired for every ending, the player online or not. A saved attempt ending after a restart has no {@link Attempt}. */
    void conclude(@NotNull ExamAttempt attempt, @NotNull AttemptOutcome outcome);
}
