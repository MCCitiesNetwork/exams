package com.minecraftcitiesnetwork.exams.core.exam;

import java.util.List;
import java.util.stream.IntStream;
import org.jetbrains.annotations.NotNull;

/**
 * One question an attempt drew, as it was shown: enough to show it again from the exam file.
 *
 * @param position the question's index in the exam file
 * @param order    the file index of each answer, in the order shown: {@code order.get(0)} is letter A
 */
public record DrawnQuestion(int position, @NotNull List<Integer> order) {

    public DrawnQuestion {
        order = List.copyOf(order);
    }

    /** Whether the order holds each of {@code answers} answers exactly once. */
    boolean reorders(int answers) {
        return this.order.stream().sorted().toList().equals(IntStream.range(0, answers).boxed().toList());
    }
}
