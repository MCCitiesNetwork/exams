package com.minecraftcitiesnetwork.exams.core.exam;

import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * A question as one attempt shows it: drawn from the pool, with its answers in the order shown.
 *
 * @param index   zero-based position in the attempt
 * @param answers in the order shown, so letter A is the first
 * @param correct index into {@code answers}
 */
public record ShownQuestion(int index, @NotNull String prompt, @NotNull List<String> answers, int correct) {

    public ShownQuestion {
        answers = List.copyOf(answers);
    }
}
