package com.minecraftcitiesnetwork.exams.core.history;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** A finished attempt, as history keeps it. {@code percent} is 0 to 100. */
public record AttemptRecord(@NotNull UUID player, @NotNull String examId, @NotNull AttemptOutcome outcome,
                            double percent, @NotNull Instant started, @NotNull Instant finished) {
}
