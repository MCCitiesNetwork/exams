package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.Question;
import com.minecraftcitiesnetwork.exams.core.exam.Rewards;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ExamPlaceholdersTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-21T12:00:00Z");

    private static ExamDefinition exam(String id, long retakeCooldownSeconds) {
        return new ExamDefinition(id, id, 0, 79, List.of(), List.of(), false, null, 0, false, retakeCooldownSeconds, 0,
                Rewards.EMPTY, List.of(), List.of(), List.of(new Question("Q", List.of("A"), 0, true)));
    }

    private static AttemptRecord attempt(String exam, AttemptOutcome outcome, double percent, Instant finished) {
        return new AttemptRecord(PLAYER, exam, outcome, percent, finished.minusSeconds(30), finished);
    }

    /** driver: failed at 40%, then 66.6%; retake cooldown 1 hour. pilot: no cooldown. */
    private final ExamPlaceholders placeholders = new ExamPlaceholders(
            id -> switch (id) {
                case "driver", "developer_licence" -> Optional.of(exam(id, 3600));
                case "pilot" -> Optional.of(exam(id, 0));
                default -> Optional.empty();
            },
            () -> T0.plusSeconds(600));

    private final PlayerRecord record = PlayerRecord.of(List.of(
            attempt("driver", AttemptOutcome.FAILED, 40, T0.minusSeconds(60)),
            attempt("driver", AttemptOutcome.FAILED, 66.6, T0)));

    private String value(String params, Set<String> permissions) {
        return this.placeholders.value(params, Optional.of(this.record), permissions::contains);
    }

    @Test
    void passedIsTrueFromTheRecordOrTheExamPermission() {
        Assertions.assertEquals("false", value("passed_driver", Set.of()));
        Assertions.assertEquals("true", value("passed_driver", Set.of("exams.exam.driver")));
    }

    @Test
    void bestIsAWholePercentAndEmptyWithoutAScoredAttempt() {
        Assertions.assertEquals("67", value("best_driver", Set.of()));
        Assertions.assertEquals("", value("best_pilot", Set.of()));
    }

    @Test
    void attemptsCountsEveryAttempt() {
        Assertions.assertEquals("2", value("attempts_driver", Set.of()));
    }

    @Test
    void cooldownIsTheSecondsLeftRoundedUp() {
        Assertions.assertEquals("3000", value("cooldown_driver", Set.of()));
        Assertions.assertEquals("0", value("cooldown_pilot", Set.of()));
    }

    @Test
    void examIdsMayContainUnderscores() {
        Assertions.assertEquals("0", value("attempts_developer_licence", Set.of()));
    }

    @Test
    void anUnknownExamGivesEmptyText() {
        Assertions.assertEquals("", value("passed_nope", Set.of()));
    }

    @Test
    void aPlayerWhoseRecordIsNotLoadedGivesEmptyText() {
        Assertions.assertEquals("", this.placeholders.value("passed_driver", Optional.empty(), node -> true));
    }

    @Test
    void anUnknownPlaceholderIsLeftForPlaceholderApi() {
        Assertions.assertNull(value("score_driver", Set.of()));
        Assertions.assertNull(value("passed", Set.of()));
    }
}
