package com.minecraftcitiesnetwork.exams.core.exam;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Builds exam definitions for tests. */
final class Exams {

    private Exams() {
    }

    /** {@code count} questions; question {@code i} has answers "q{i}a0".."q{i}a3" and answer {@code i % 4} is correct. */
    static @NotNull List<Question> questions(int count) {
        List<Question> questions = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            List<String> answers = List.of("q" + i + "a0", "q" + i + "a1", "q" + i + "a2", "q" + i + "a3");
            questions.add(new Question("Question " + i, answers, i % 4, true));
        }
        return questions;
    }

    static @NotNull ExamDefinition exam(@NotNull List<Question> questions, double passPercentage) {
        return new ExamDefinition("driver", "Drivers Licence", 50, passPercentage, List.of(), List.of(), false, null,
                0, false, 0, 0, Rewards.EMPTY, List.of(), List.of(), questions);
    }

    static @NotNull ExamDefinition pooled(@NotNull List<Question> questions, int perAttempt, boolean shuffle) {
        return new ExamDefinition("driver", "Drivers Licence", 50, 79, List.of(), List.of(), false, null,
                perAttempt, shuffle, 0, 0, Rewards.EMPTY, List.of(), List.of(), questions);
    }

    static @NotNull ExamDefinition timed(long timeLimitSeconds) {
        return new ExamDefinition("driver", "Drivers Licence", 50, 79, List.of(), List.of(), false, null,
                0, false, 0, timeLimitSeconds, Rewards.EMPTY, List.of(), List.of(), questions(2));
    }

    static @NotNull ExamDefinition withCost(double cost) {
        return new ExamDefinition("driver", "Drivers Licence", cost, 79, List.of(), List.of(), false, null,
                0, false, 0, 0, Rewards.EMPTY, List.of(), List.of(), questions(2));
    }
}
