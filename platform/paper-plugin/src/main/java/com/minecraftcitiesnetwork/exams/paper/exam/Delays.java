package com.minecraftcitiesnetwork.exams.paper.exam;

import java.time.Duration;
import org.jetbrains.annotations.NotNull;

/** Runs a task later on the main thread. */
public interface Delays {

    /** A scheduled task; cancelling one that already ran does nothing. */
    interface Scheduled {
        void cancel();
    }

    @NotNull Scheduled schedule(@NotNull Duration delay, @NotNull Runnable task);
}
