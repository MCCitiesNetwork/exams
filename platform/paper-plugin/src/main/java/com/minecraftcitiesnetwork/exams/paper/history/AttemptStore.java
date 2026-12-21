package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Where finished attempts are kept. Every method blocks: call it off the main thread. Failures throw. */
public interface AttemptStore {

    /** @param limit the most to return, newest first; negative for all */
    @NotNull List<AttemptRecord> byPlayer(@NotNull UUID player, int limit);

    void insert(@NotNull AttemptRecord attempt);
}
