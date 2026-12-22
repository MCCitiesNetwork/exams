package com.minecraftcitiesnetwork.exams.core.history;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PlayerRecordTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-21T12:00:00Z");

    private static AttemptRecord attempt(String exam, AttemptOutcome outcome, double percent, Instant finished) {
        return new AttemptRecord(PLAYER, exam, outcome, percent, finished.minusSeconds(60), finished);
    }

    @Test
    void anExamNeverAttemptedHasAnEmptyRecord() {
        ExamRecord none = PlayerRecord.of(List.of()).exam("driver");
        Assertions.assertEquals(0, none.attempts());
        Assertions.assertTrue(none.best().isEmpty());
        Assertions.assertFalse(none.passed());
        Assertions.assertTrue(none.lastFinished().isEmpty());
    }

    @Test
    void attemptsSummariseToCountBestAndTheLatestFinish() {
        PlayerRecord record = PlayerRecord.of(List.of(
                attempt("driver", AttemptOutcome.FAILED, 50.0, T0),
                attempt("driver", AttemptOutcome.FAILED, 75.0, T0.plusSeconds(10)),
                attempt("pilot", AttemptOutcome.PASSED, 100.0, T0)));
        ExamRecord driver = record.exam("driver");
        Assertions.assertEquals(2, driver.attempts());
        Assertions.assertEquals(75.0, driver.best().orElseThrow());
        Assertions.assertFalse(driver.passed());
        Assertions.assertEquals(T0.plusSeconds(10), driver.lastFinished().orElseThrow());
        Assertions.assertEquals(AttemptOutcome.FAILED, driver.lastOutcome().orElseThrow());
        Assertions.assertTrue(record.exam("pilot").passed());
    }

    @Test
    void aPassStaysPassedAfterALaterFailure() {
        PlayerRecord record = PlayerRecord.of(List.of(attempt("driver", AttemptOutcome.PASSED, 100.0, T0)))
                .with(attempt("driver", AttemptOutcome.FAILED, 10.0, T0.plusSeconds(5)));
        Assertions.assertTrue(record.exam("driver").passed());
        Assertions.assertEquals(2, record.exam("driver").attempts());
    }

    @Test
    void aCancelledAttemptCountsButHasNoScoreTowardsBest() {
        ExamRecord driver = PlayerRecord.of(List.of(attempt("driver", AttemptOutcome.CANCELLED, 0.0, T0))).exam("driver");
        Assertions.assertEquals(1, driver.attempts());
        Assertions.assertTrue(driver.best().isEmpty());
    }

    @Test
    void theCooldownRunsFromTheLastAttemptThatDidNotPass() {
        ExamRecord failed = PlayerRecord.of(List.of(attempt("driver", AttemptOutcome.FAILED, 50.0, T0))).exam("driver");
        Assertions.assertEquals(T0.plusSeconds(3600), RetakeRule.cooldownEnds(failed, 3600).orElseThrow());
        Assertions.assertEquals(Duration.ofSeconds(1), RetakeRule.remaining(failed, 3600, T0.plusSeconds(3599)));
        Assertions.assertEquals(Duration.ZERO, RetakeRule.remaining(failed, 3600, T0.plusSeconds(3600)));
    }

    @Test
    void noCooldownAfterAPassWithoutAttemptsOrWhenTheExamHasNone() {
        ExamRecord passed = PlayerRecord.of(List.of(attempt("driver", AttemptOutcome.PASSED, 100.0, T0))).exam("driver");
        Assertions.assertTrue(RetakeRule.cooldownEnds(passed, 3600).isEmpty());
        Assertions.assertTrue(RetakeRule.cooldownEnds(ExamRecord.NONE, 3600).isEmpty());
        ExamRecord failed = PlayerRecord.of(List.of(attempt("driver", AttemptOutcome.TIMED_OUT, 50.0, T0))).exam("driver");
        Assertions.assertTrue(RetakeRule.cooldownEnds(failed, 0).isEmpty());
    }

    @Test
    void anExamThatChangedUnderThePlayerStartsNoCooldown() {
        ExamRecord changed = PlayerRecord.of(List.of(attempt("driver", AttemptOutcome.EXAM_CHANGED, 50.0, T0))).exam("driver");
        Assertions.assertEquals(Duration.ZERO, RetakeRule.remaining(changed, 3600, T0.plusSeconds(1)));
        Assertions.assertTrue(changed.best().isEmpty());
        ExamRecord cancelled = PlayerRecord.of(List.of(attempt("driver", AttemptOutcome.CANCELLED, 50.0, T0))).exam("driver");
        Assertions.assertEquals(Duration.ofSeconds(3599), RetakeRule.remaining(cancelled, 3600, T0.plusSeconds(1)));
    }
}
