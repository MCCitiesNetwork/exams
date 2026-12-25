package com.minecraftcitiesnetwork.exams.core.storage;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.history.ExamRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** One player's attempts at one exam, added up by the database. */
public record ExamSummaryEntity(@NotNull String examId, int attempts, @Nullable Double best, boolean passed,
                                @NotNull Instant lastFinished, @NotNull String lastOutcome) {

    /** One player's summaries, one per exam, as their record. */
    public static @NotNull PlayerRecord toPlayerRecord(@NotNull List<ExamSummaryEntity> summaries) {
        return PlayerRecord.of(summaries.stream().collect(Collectors.toMap(ExamSummaryEntity::examId, ExamSummaryEntity::toRecord)));
    }

    public @NotNull ExamRecord toRecord() {
        return new ExamRecord(this.attempts, this.best == null ? OptionalDouble.empty() : OptionalDouble.of(this.best),
                this.passed, Optional.of(this.lastFinished), Optional.of(AttemptOutcome.valueOf(this.lastOutcome)));
    }
}
