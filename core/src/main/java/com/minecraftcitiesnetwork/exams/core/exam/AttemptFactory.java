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
        List<Question> drawn = draw(exam);
        List<ShownQuestion> shown = new ArrayList<>(drawn.size());
        for (int i = 0; i < drawn.size(); i++) {
            shown.add(show(i, drawn.get(i), exam.shuffleAnswers()));
        }
        Instant deadline = exam.timeLimitSeconds() > 0 ? now.plus(Duration.ofSeconds(exam.timeLimitSeconds())) : null;
        return new Attempt(exam, player, shown, now, deadline);
    }

    /** A random selection of the pool size, kept in file order so the exam still reads in sequence. */
    private @NotNull List<Question> draw(@NotNull ExamDefinition exam) {
        List<Question> all = exam.questions();
        int size = exam.questionsPerAttempt();
        if (size <= 0 || size >= all.size()) {
            return all;
        }
        List<Integer> positions = new ArrayList<>(all.size());
        for (int i = 0; i < all.size(); i++) {
            positions.add(i);
        }
        shuffle(positions);
        List<Integer> chosen = new ArrayList<>(positions.subList(0, size));
        Collections.sort(chosen);
        List<Question> drawn = new ArrayList<>(size);
        for (int position : chosen) {
            drawn.add(all.get(position));
        }
        return drawn;
    }

    private @NotNull ShownQuestion show(int index, @NotNull Question question, boolean examShuffles) {
        List<Integer> order = new ArrayList<>(question.answers().size());
        for (int i = 0; i < question.answers().size(); i++) {
            order.add(i);
        }
        if (examShuffles && question.shuffle()) {
            shuffle(order);
        }
        List<String> answers = new ArrayList<>(order.size());
        for (int original : order) {
            answers.add(question.answers().get(original));
        }
        return new ShownQuestion(index, question.prompt(), answers, order.indexOf(question.correct()));
    }

    // Fisher-Yates with the injected generator; Collections.shuffle wants a java.util.Random.
    private void shuffle(@NotNull List<Integer> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            Collections.swap(list, i, this.random.nextInt(i + 1));
        }
    }
}
