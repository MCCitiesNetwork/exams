package com.minecraftcitiesnetwork.exams.core.exam;

import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * One question as the exam file writes it.
 *
 * @param prompt  MiniMessage
 * @param answers MiniMessage, in file order
 * @param correct index into {@code answers}
 * @param shuffle whether its answers may be shuffled when the exam shuffles; false pins answers
 *                such as "All of the above" in place
 */
public record Question(@NotNull String prompt, @NotNull List<String> answers, int correct, boolean shuffle) {

    public Question {
        answers = List.copyOf(answers);
        if (correct < 0 || correct >= answers.size()) {
            throw new IllegalArgumentException("Correct answer " + correct + " is not one of " + answers.size());
        }
    }
}
