package com.minecraftcitiesnetwork.exams.core.storage;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** One row of OpenAttempt. */
public record OpenAttemptEntity(@NotNull UUID playerUuid, @NotNull String examId, @NotNull String examName,
                                @NotNull String fingerprint, @Nullable String feeAccount, double fee, double passPercentage,
                                @NotNull String draw, int questionCount, int questionIndex, int correctAnswers,
                                @NotNull Instant startedTime, @Nullable Long timeLeftMillis) {

    public static @NotNull OpenAttemptEntity of(@NotNull SavedAttempt attempt) {
        return new OpenAttemptEntity(attempt.playerId(), attempt.examId(), attempt.examName(), attempt.fingerprint(),
                attempt.feeAccount(), attempt.fee(), attempt.passPercentage(), attempt.draw(), attempt.questionCount(),
                attempt.questionIndex(), attempt.correctAnswers(), attempt.started(),
                attempt.timeLeft() == null ? null : attempt.timeLeft().toMillis());
    }

    public @NotNull SavedAttempt toSaved() {
        return new SavedAttempt(this.playerUuid, this.examId, this.examName, this.fingerprint, this.feeAccount, this.fee,
                this.passPercentage, this.draw, this.questionCount, this.questionIndex, this.correctAnswers,
                this.startedTime, this.timeLeftMillis == null ? null : Duration.ofMillis(this.timeLeftMillis));
    }
}
