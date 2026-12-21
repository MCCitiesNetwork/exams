package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** The OpenAttempt table. Every method blocks: call it off the main thread, or at startup. Failures throw. */
public interface OpenAttemptStore {

    void save(@NotNull SavedAttempt attempt);

    void delete(@NotNull UUID player);

    /**
     * Every saved attempt. A row that cannot be read comes back with no questions and no
     * fingerprint, so it ends as an exam that changed: cancelled, its fee refunded.
     */
    @NotNull List<SavedAttempt> all();
}
