package com.minecraftcitiesnetwork.exams.core.exam;

import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An open attempt as saved, so it can carry on after a restart. It holds what it needs without the
 * exam's definition, which may have changed or gone by the time the player is back. Nothing here
 * is checked: {@link AttemptFactory#restore} refuses what does not fit.
 *
 * @param fingerprint {@link ExamFingerprint} of the exam when the attempt started
 * @param feeAccount  where the fee went, as the economy named it when it took the fee; null for nowhere
 * @param draw        the questions and answer orders, as {@link DrawCodec} writes them
 * @param timeLeft    of the time limit when saved; null without one. It counts down only while the
 *                    server runs
 */
public record SavedAttempt(@NotNull UUID playerId, @NotNull String examId, @NotNull String examName,
                           @NotNull String fingerprint, @Nullable String feeAccount, double fee, double passPercentage,
                           @NotNull String draw, int questionCount, int questionIndex, int correctAnswers,
                           @NotNull Instant started, @Nullable Duration timeLeft) implements ExamAttempt {

    /** The attempt as it stands at {@code now}, with what was paid for it and to which account. */
    public static @NotNull SavedAttempt of(@NotNull Attempt attempt, double fee, @Nullable String feeAccount,
                                           @NotNull Instant now) {
        ExamDefinition exam = attempt.exam();
        return new SavedAttempt(attempt.playerId(), exam.id(), exam.name(), attempt.fingerprint(), feeAccount, fee,
                exam.passPercentage(), DrawCodec.encode(attempt.draw()), attempt.questionCount(), attempt.questionIndex(),
                attempt.correctAnswers(), attempt.started(), attempt.timeLeft(now).orElse(null));
    }

    /** Whether {@code exam} still asks what the player was answering. */
    public boolean fits(@NotNull ExamDefinition exam) {
        return ExamFingerprint.of(exam).equals(this.fingerprint);
    }

    @Override
    public double score() {
        return this.questionCount == 0 ? 0.0 : (double) this.correctAnswers / this.questionCount;
    }

    @Override
    public boolean passed() {
        return Attempt.reaches(this.correctAnswers, this.questionCount, this.passPercentage);
    }
}
