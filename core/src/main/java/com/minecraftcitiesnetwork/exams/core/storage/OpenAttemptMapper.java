package com.minecraftcitiesnetwork.exams.core.storage;

import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Vendor-neutral contract. The SQL lives on the vendor sub-interface. */
public interface OpenAttemptMapper {

    /** Writes the player's open attempt, replacing the one saved before. */
    int upsert(@NotNull OpenAttemptEntity attempt);

    int delete(@NotNull UUID playerUuid);

    @NotNull List<OpenAttemptEntity> selectAll();
}
