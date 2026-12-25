package com.minecraftcitiesnetwork.exams.core.storage;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Vendor-neutral contract. The SQL lives on the vendor sub-interface. */
public interface ExamAttemptMapper {

    int insert(@NotNull ExamAttemptEntity attempt);

    /** @return the player's attempts, newest first, at most {@code limit} */
    @NotNull List<ExamAttemptEntity> selectByPlayer(@NotNull UUID playerUuid, int limit);

    /** @return one summary per exam the player has attempted, as {@code ExamRecord} adds attempts up */
    default @NotNull List<ExamSummaryEntity> selectSummaries(@NotNull UUID playerUuid) {
        // AttemptOutcome owns which outcomes count, so the SQL is given them.
        return selectSummaries(playerUuid, Arrays.stream(AttemptOutcome.values()).filter(AttemptOutcome::scored)
                .map(AttemptOutcome::name).toList(), AttemptOutcome.PASSED.name());
    }

    @NotNull List<ExamSummaryEntity> selectSummaries(@NotNull UUID playerUuid, @NotNull List<String> scored,
                                                     @NotNull String passed);
}
