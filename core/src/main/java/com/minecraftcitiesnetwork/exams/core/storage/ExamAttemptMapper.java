package com.minecraftcitiesnetwork.exams.core.storage;

import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Vendor-neutral contract. The SQL lives on the vendor sub-interface. */
public interface ExamAttemptMapper {

    int insert(@NotNull ExamAttemptEntity attempt);

    /** @return the player's attempts, newest first, at most {@code limit} */
    @NotNull List<ExamAttemptEntity> selectByPlayer(@NotNull UUID playerUuid, int limit);

    /** @return one summary per exam the player has attempted */
    @NotNull List<ExamSummaryEntity> selectSummaries(@NotNull UUID playerUuid);
}
