package com.minecraftcitiesnetwork.exams.core.storage;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** One row of ExamAttempt. The outcome is stored by name. */
public record ExamAttemptEntity(@NotNull UUID playerUuid, @NotNull String examId, @NotNull String outcome,
                                double percent, @NotNull Instant startedTime, @NotNull Instant finishedTime) {

    public static @NotNull ExamAttemptEntity of(@NotNull AttemptRecord attempt) {
        return new ExamAttemptEntity(attempt.player(), attempt.examId(), attempt.outcome().name(), attempt.percent(),
                attempt.started(), attempt.finished());
    }

    public @NotNull AttemptRecord toRecord() {
        return new AttemptRecord(this.playerUuid, this.examId, AttemptOutcome.valueOf(this.outcome), this.percent,
                this.startedTime, this.finishedTime);
    }
}
