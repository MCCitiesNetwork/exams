package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Where finished attempts are kept. Every method blocks: call it off the main thread. Failures throw. */
public interface AttemptStore {

    /** @return the player's latest attempts, at most {@code limit}, newest first */
    @NotNull List<AttemptRecord> byPlayer(@NotNull UUID player, int limit);

    /** Everything the player's attempts add up to. */
    @NotNull PlayerRecord recordOf(@NotNull UUID player);

    void insert(@NotNull AttemptRecord attempt);
}
