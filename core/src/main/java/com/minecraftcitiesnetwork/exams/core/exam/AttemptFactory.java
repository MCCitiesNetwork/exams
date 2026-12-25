package com.minecraftcitiesnetwork.exams.core.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;
import org.jetbrains.annotations.NotNull;

/** Starts attempts: draws each attempt's questions and the order of their answers. */
public final class AttemptFactory {

    private final RandomGenerator random;

    /** @param random a seeded generator in tests; a fresh one per server otherwise */
    public AttemptFactory(@NotNull RandomGenerator random) {
        this.random = random;
    }

    public @NotNull Attempt create(@NotNull ExamDefinition exam, @NotNull UUID player, @NotNull Instant now) {
        List<DrawnQuestion> draw = new ArrayList<>();
        for (int position : draw(exam)) {
            draw.add(new DrawnQuestion(position, order(exam.questions().get(position), exam.shuffleAnswers())));
        }
        Instant deadline = exam.timeLimitSeconds() > 0 ? now.plus(Duration.ofSeconds(exam.timeLimitSeconds())) : null;
        return new Attempt(exam, player, draw, now, deadline, 0, 0);
    }

    /**
     * An attempt saved earlier, as it was: the same questions, answers in the same order, its
     * progress, and from {@code now} the time it had left.
     *
     * @throws IllegalArgumentException when what was saved cannot be read or does not fit this exam
     */
    public @NotNull Attempt restore(@NotNull ExamDefinition exam, @NotNull SavedAttempt saved, @NotNull Instant now) {
        List<DrawnQuestion> draw = DrawCodec.decode(saved.draw());
        int index = saved.questionIndex();
        int correct = saved.correctAnswers();
        // An attempt with every question answered has ended, so it is never saved.
        if (draw.size() != saved.questionCount() || index < 0 || index >= draw.size() || correct < 0 || correct > index) {
            throw new IllegalArgumentException("Question " + index + " of " + saved.questionCount() + " with " + correct
                    + " right is not progress through " + draw.size() + " questions");
        }
        Instant deadline = saved.timeLeft() == null ? null : now.plus(saved.timeLeft());
        return new Attempt(exam, saved.playerId(), draw, saved.started(), deadline, index, correct);
    }

    /** The positions drawn: a random selection of the pool size, in file order so the exam still reads in sequence. */
    private @NotNull List<Integer> draw(@NotNull ExamDefinition exam) {
        List<Integer> positions = range(exam.questions().size());
        int size = exam.questionsPerAttempt();
        if (size <= 0 || size >= positions.size()) {
            return positions;
        }
        Collections.shuffle(positions, this.random);
        List<Integer> chosen = new ArrayList<>(positions.subList(0, size));
        Collections.sort(chosen);
        return chosen;
    }

    /** The file index of each answer, in the order shown. */
    private @NotNull List<Integer> order(@NotNull Question question, boolean examShuffles) {
        List<Integer> order = range(question.answers().size());
        if (examShuffles && question.shuffle()) {
            Collections.shuffle(order, this.random);
        }
        return order;
    }

    private static @NotNull List<Integer> range(int size) {
        List<Integer> range = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            range.add(i);
        }
        return range;
    }
}
