package com.minecraftcitiesnetwork.exams.core.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
        return new Attempt(exam, player, shown(exam, draw), draw, now, deadline, 0, 0);
    }

    /**
     * An attempt saved earlier, as it was: the same questions, answers in the same order, and its
     * progress.
     *
     * @param deadline when its time runs out now, or null without a time limit
     * @throws IllegalArgumentException when the draw or the progress does not fit this exam
     */
    public @NotNull Attempt restore(@NotNull ExamDefinition exam, @NotNull UUID player, @NotNull List<DrawnQuestion> draw,
                                    int index, int correct, @NotNull Instant started, @Nullable Instant deadline) {
        if (draw.isEmpty()) {
            throw new IllegalArgumentException("A saved attempt has no questions");
        }
        if (index < 0 || index > draw.size() || correct < 0 || correct > index) {
            throw new IllegalArgumentException("Question " + index + " with " + correct + " right does not fit "
                    + draw.size() + " questions");
        }
        return new Attempt(exam, player, shown(exam, draw), draw, started, deadline, index, correct);
    }

    /** @throws IllegalArgumentException for a position or an answer order the exam does not have */
    private static @NotNull List<ShownQuestion> shown(@NotNull ExamDefinition exam, @NotNull List<DrawnQuestion> draw) {
        List<ShownQuestion> shown = new ArrayList<>(draw.size());
        for (DrawnQuestion drawn : draw) {
            if (drawn.position() < 0 || drawn.position() >= exam.questions().size()) {
                throw new IllegalArgumentException("Question " + drawn.position() + " is not one of the exam's "
                        + exam.questions().size());
            }
            Question question = exam.questions().get(drawn.position());
            if (!new HashSet<>(drawn.order()).equals(new HashSet<>(range(question.answers().size())))
                    || drawn.order().size() != question.answers().size()) {
                throw new IllegalArgumentException("Answer order " + drawn.order() + " does not fit question "
                        + drawn.position() + "'s " + question.answers().size() + " answers");
            }
            List<String> answers = drawn.order().stream().map(question.answers()::get).toList();
            shown.add(new ShownQuestion(shown.size(), question.prompt(), answers, drawn.order().indexOf(question.correct())));
        }
        return shown;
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
