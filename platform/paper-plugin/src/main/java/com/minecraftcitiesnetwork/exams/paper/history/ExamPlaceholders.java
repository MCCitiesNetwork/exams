package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.history.ExamPasses;
import com.minecraftcitiesnetwork.exams.core.history.ExamRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import com.minecraftcitiesnetwork.exams.core.history.RetakeRule;
import com.minecraftcitiesnetwork.exams.paper.screen.Durations;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The values behind {@code %exams_<kind>_<exam id>%}: passed (true or false), best (whole
 * percent), attempts, and cooldown (seconds left). Kept apart from PlaceholderAPI so it is tested
 * without it.
 */
public final class ExamPlaceholders {

    private final Function<String, Optional<ExamDefinition>> exams;
    private final Supplier<Instant> clock;

    /** @param exams the loaded exam with an id, or empty when there is none */
    public ExamPlaceholders(@NotNull Function<String, Optional<ExamDefinition>> exams, @NotNull Supplier<Instant> clock) {
        this.exams = exams;
        this.clock = clock;
    }

    /**
     * @param record        empty when the player is offline or still loading
     * @param hasPermission whether the player has a permission node
     * @return null for a placeholder Exams does not have; empty text when there is nothing to say
     */
    public @Nullable String value(@NotNull String params, @NotNull Optional<PlayerRecord> record,
                                  @NotNull Predicate<String> hasPermission) {
        int split = params.indexOf('_');
        if (split <= 0 || split == params.length() - 1) {
            return null;
        }
        String kind = params.substring(0, split);
        String examId = params.substring(split + 1);
        if (!kind.equals("passed") && !kind.equals("best") && !kind.equals("attempts") && !kind.equals("cooldown")) {
            return null;
        }
        Optional<ExamDefinition> definition = this.exams.apply(examId);
        if (definition.isEmpty() || record.isEmpty()) {
            return "";
        }
        ExamRecord exam = record.get().exam(examId);
        return switch (kind) {
            case "passed" -> String.valueOf(ExamPasses.passed(exam, examId, hasPermission));
            case "best" -> exam.best().isPresent() ? String.valueOf(Math.round(exam.best().getAsDouble())) : "";
            case "attempts" -> String.valueOf(exam.attempts());
            default -> String.valueOf(Durations.wholeSeconds(
                    RetakeRule.remaining(exam, definition.get().retakeCooldownSeconds(), this.clock.get())));
        };
    }
}
