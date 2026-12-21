package com.minecraftcitiesnetwork.exams.core.history;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** A finished attempt, as history keeps it. {@code score} is 0.0 to 1.0. */
public record AttemptRecord(@NotNull UUID player, @NotNull String examId, @NotNull AttemptOutcome outcome,
                            double score, @NotNull Instant started, @NotNull Instant finished) {
}
