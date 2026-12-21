package com.minecraftcitiesnetwork.exams.core.history;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/**
 * When a player may try an exam again. Any attempt that does not pass, cancelled and abandoned
 * included, starts the cooldown: otherwise cancelling would be a free look at the questions.
 */
public final class RetakeRule {

    private RetakeRule() {
    }

    /** @return when the cooldown ends, or empty if there is none */
    public static @NotNull Optional<Instant> cooldownEnds(@NotNull ExamRecord record, long cooldownSeconds) {
        if (cooldownSeconds <= 0 || record.lastFinished().isEmpty()
                || record.lastOutcome().orElse(AttemptOutcome.PASSED) == AttemptOutcome.PASSED) {
            return Optional.empty();
        }
        return Optional.of(record.lastFinished().get().plusSeconds(cooldownSeconds));
    }

    /** @return the time left, or {@link Duration#ZERO} when a retake is allowed */
    public static @NotNull Duration remaining(@NotNull ExamRecord record, long cooldownSeconds, @NotNull Instant now) {
        return cooldownEnds(record, cooldownSeconds)
                .filter(now::isBefore)
                .map(end -> Duration.between(now, end))
                .orElse(Duration.ZERO);
    }
}
