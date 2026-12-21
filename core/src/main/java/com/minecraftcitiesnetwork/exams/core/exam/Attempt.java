package com.minecraftcitiesnetwork.exams.core.exam;

import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** One player's attempt at an exam. Not thread-safe: the paper module uses it on the main thread. */
public final class Attempt implements ExamAttempt {

    private final ExamDefinition exam;
    private final UUID playerId;
    private final List<ShownQuestion> questions;
    private final Instant started;
    private final @Nullable Instant deadline;
    private int index;
    private int correct;

    Attempt(@NotNull ExamDefinition exam, @NotNull UUID playerId, @NotNull List<ShownQuestion> questions,
            @NotNull Instant started, @Nullable Instant deadline) {
        this.exam = exam;
        this.playerId = playerId;
        this.questions = List.copyOf(questions);
        this.started = started;
        this.deadline = deadline;
    }

    public @NotNull ExamDefinition exam() {
        return this.exam;
    }

    @Override
    public @NotNull String examId() {
        return this.exam.id();
    }

    @Override
    public @NotNull String examName() {
        return this.exam.name();
    }

    @Override
    public @NotNull UUID playerId() {
        return this.playerId;
    }

    @Override
    public int questionIndex() {
        return this.index;
    }

    @Override
    public int questionCount() {
        return this.questions.size();
    }

    public @NotNull Instant started() {
        return this.started;
    }

    public @NotNull Optional<Instant> deadline() {
        return Optional.ofNullable(this.deadline);
    }

    /** @return the time left before the deadline, never negative; empty without a time limit */
    public @NotNull Optional<Duration> timeLeft(@NotNull Instant now) {
        return deadline().map(end -> now.isBefore(end) ? Duration.between(now, end) : Duration.ZERO);
    }

    public boolean expired(@NotNull Instant now) {
        return this.deadline != null && !now.isBefore(this.deadline);
    }

    public boolean finished() {
        return this.index >= this.questions.size();
    }

    /** The question to answer next, or empty once every question is answered. */
    public @NotNull Optional<ShownQuestion> currentQuestion() {
        return finished() ? Optional.empty() : Optional.of(this.questions.get(this.index));
    }

    /**
     * @param questionIndex the question the player saw when answering
     * @param shownAnswer   index into that question's answers as shown
     */
    public @NotNull AnswerResult answer(int questionIndex, int shownAnswer) {
        if (finished() || questionIndex != this.index) {
            return new AnswerResult.StaleQuestion();
        }
        ShownQuestion question = this.questions.get(this.index);
        if (shownAnswer < 0 || shownAnswer >= question.answers().size()) {
            return new AnswerResult.NoSuchAnswer();
        }
        if (shownAnswer == question.correct()) {
            this.correct++;
        }
        this.index++;
        return finished() ? new AnswerResult.Finished() : new AnswerResult.Accepted();
    }

    @Override
    public double score() {
        return this.questions.isEmpty() ? 0.0 : (double) this.correct / this.questions.size();
    }

    @Override
    public boolean passed() {
        double mark = this.exam.passPercentage();
        if (mark <= 0) {
            return true;
        }
        if (mark > 100 || this.questions.isEmpty()) {
            return false;
        }
        // Compared in whole-question terms, so 7 of 8 against 87.5% is not lost to rounding.
        return this.correct * 100.0 >= mark * this.questions.size();
    }
}
