package com.minecraftcitiesnetwork.exams.core.history;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalDouble;
import org.jetbrains.annotations.NotNull;

/**
 * One player's attempts at one exam, summarised.
 *
 * @param best the best score of attempts that were scored: cancelled and abandoned ones are not
 */
public record ExamRecord(int attempts, @NotNull OptionalDouble best, boolean passed,
                         @NotNull Optional<Instant> lastFinished, @NotNull Optional<AttemptOutcome> lastOutcome) {

    public static final ExamRecord NONE = new ExamRecord(0, OptionalDouble.empty(), false, Optional.empty(), Optional.empty());

    @NotNull ExamRecord with(@NotNull AttemptRecord attempt) {
        OptionalDouble best = this.best;
        if (attempt.outcome().scored() && (best.isEmpty() || attempt.percent() > best.getAsDouble())) {
            best = OptionalDouble.of(attempt.percent());
        }
        boolean later = this.lastFinished.isEmpty() || !attempt.finished().isBefore(this.lastFinished.get());
        return new ExamRecord(
                this.attempts + 1,
                best,
                this.passed || attempt.outcome() == AttemptOutcome.PASSED,
                later ? Optional.of(attempt.finished()) : this.lastFinished,
                later ? Optional.of(attempt.outcome()) : this.lastOutcome);
    }
}
