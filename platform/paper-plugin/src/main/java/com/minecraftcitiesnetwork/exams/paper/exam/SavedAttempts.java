package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/**
 * Where open attempts are kept so they outlast a restart. Called on the main thread; the writes
 * happen elsewhere, in the order they were asked for.
 */
public interface SavedAttempts {

    /** Replaces whatever was saved for the attempt's player. */
    void save(@NotNull SavedAttempt attempt);

    void delete(@NotNull UUID player);
}
