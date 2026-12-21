package com.minecraftcitiesnetwork.exams.core.exam;

import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An open attempt as saved, so it can carry on after a restart. It holds what it needs without the
 * exam's definition, which may have changed or gone by the time the player is back.
 *
 * @param fingerprint {@link ExamFingerprint} of the exam when the attempt started
 * @param feeAccount  where the fee went, or null for Exams' own account
 * @param timeLeft    of the time limit when saved; null without one. It counts down only while the
 *                    server runs
 */
public record SavedAttempt(@NotNull UUID playerId, @NotNull String examId, @NotNull String examName,
                           @NotNull String fingerprint, @Nullable String feeAccount, double fee, double passPercentage,
                           @NotNull List<DrawnQuestion> draw, int questionIndex, int correctAnswers,
                           @NotNull Instant started, @Nullable Duration timeLeft) implements ExamAttempt {

    public SavedAttempt {
        draw = List.copyOf(draw);
        if (questionIndex < 0 || questionIndex > draw.size() || correctAnswers < 0 || correctAnswers > questionIndex) {
            throw new IllegalArgumentException("Question " + questionIndex + " with " + correctAnswers
                    + " right is not progress through " + draw.size() + " questions");
        }
    }

    /** The attempt as it stands at {@code now}, with what was paid for it. */
    public static @NotNull SavedAttempt of(@NotNull Attempt attempt, double fee, @NotNull Instant now) {
        ExamDefinition exam = attempt.exam();
        return new SavedAttempt(attempt.playerId(), exam.id(), exam.name(), ExamFingerprint.of(exam), exam.feeAccount(), fee,
                exam.passPercentage(), attempt.draw(), attempt.questionIndex(), attempt.correctAnswers(), attempt.started(),
                attempt.timeLeft(now).orElse(null));
    }

    @Override
    public int questionCount() {
        return this.draw.size();
    }

    @Override
    public double score() {
        return this.draw.isEmpty() ? 0.0 : (double) this.correctAnswers / this.draw.size();
    }

    @Override
    public boolean passed() {
        return Attempt.reaches(this.correctAnswers, this.draw.size(), this.passPercentage);
    }
}
