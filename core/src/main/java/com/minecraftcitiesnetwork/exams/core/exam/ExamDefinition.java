package com.minecraftcitiesnetwork.exams.core.exam;

import java.math.BigDecimal;
import java.math.RoundingMode;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One exam as its file defines it.
 *
 * @param id                    the exam's key in its file
 * @param name                  display name, MiniMessage
 * @param passPercentage        0 always passes; above 100 never does
 * @param prerequisites         ids of exams that must be passed first
 * @param feeAccount            the account the fee goes to, or null for the plugin's own
 * @param questionsPerAttempt   how many questions each attempt draws; 0 for all of them
 * @param retakeCooldownSeconds how long after an attempt that did not pass before the next; 0 for none
 * @param timeLimitSeconds      0 for no limit
 */
public record ExamDefinition(
        @NotNull String id,
        @NotNull String name,
        double cost,
        double passPercentage,
        @NotNull List<String> prerequisites,
        @NotNull List<Requirement> requirements,
        boolean refundOnCancel,
        @Nullable String feeAccount,
        int questionsPerAttempt,
        boolean shuffleAnswers,
        long retakeCooldownSeconds,
        long timeLimitSeconds,
        @NotNull Rewards rewards,
        @NotNull List<String> takeCommands,
        @NotNull List<String> passCommands,
        @NotNull List<Question> questions
) {

    /** The fee is rounded here, half up to cents, so what is charged is what is shown. */
    public ExamDefinition {
        cost = BigDecimal.valueOf(cost).setScale(2, RoundingMode.HALF_UP).doubleValue();
        prerequisites = List.copyOf(prerequisites);
        requirements = List.copyOf(requirements);
        takeCommands = List.copyOf(takeCommands);
        passCommands = List.copyOf(passCommands);
        questions = List.copyOf(questions);
    }
}
