package com.minecraftcitiesnetwork.exams.core.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class AttemptTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");
    private static final UUID PLAYER = UUID.randomUUID();

    private static Attempt attempt(ExamDefinition exam) {
        return new AttemptFactory(new Random(7)).create(exam, PLAYER, NOW);
    }

    /** Answers every question, the first {@code right} of them correctly. */
    private static void answer(Attempt attempt, int right) {
        int count = attempt.questionCount();
        for (int i = 0; i < count; i++) {
            ShownQuestion shown = attempt.currentQuestion().orElseThrow();
            int pick = i < right ? shown.correct() : (shown.correct() + 1) % shown.answers().size();
            attempt.answer(i, pick);
        }
    }

    @Test
    void theScoreIsTheShareOfQuestionsAnsweredCorrectly() {
        Attempt attempt = attempt(Exams.exam(Exams.questions(8), 79));
        answer(attempt, 7);
        Assertions.assertEquals(0.875, attempt.score(), 1e-9);
        Assertions.assertTrue(attempt.passed());
    }

    @Test
    void aScoreJustUnderThePassMarkFails() {
        Attempt attempt = attempt(Exams.exam(Exams.questions(4), 75));
        answer(attempt, 2);
        Assertions.assertFalse(attempt.passed());
        Attempt atTheMark = attempt(Exams.exam(Exams.questions(4), 75));
        answer(atTheMark, 3);
        Assertions.assertTrue(atTheMark.passed());
    }

    @Test
    void aPassMarkOfZeroAlwaysPassesAndAboveAHundredNeverDoes() {
        Attempt zero = attempt(Exams.exam(Exams.questions(2), 0));
        answer(zero, 0);
        Assertions.assertTrue(zero.passed());
        Attempt impossible = attempt(Exams.exam(Exams.questions(2), 101));
        answer(impossible, 2);
        Assertions.assertFalse(impossible.passed());
    }

    @Test
    void answersMoveThroughTheQuestionsAndTheLastOneFinishes() {
        Attempt attempt = attempt(Exams.exam(Exams.questions(2), 50));
        Assertions.assertInstanceOf(AnswerResult.Accepted.class, attempt.answer(0, 0));
        Assertions.assertEquals(1, attempt.questionIndex());
        Assertions.assertInstanceOf(AnswerResult.Finished.class, attempt.answer(1, 0));
        Assertions.assertTrue(attempt.currentQuestion().isEmpty());
    }

    @Test
    void anAnswerForAnotherQuestionOrOutOfRangeIsRefused() {
        Attempt attempt = attempt(Exams.exam(Exams.questions(2), 50));
        Assertions.assertInstanceOf(AnswerResult.StaleQuestion.class, attempt.answer(1, 0));
        Assertions.assertInstanceOf(AnswerResult.NoSuchAnswer.class, attempt.answer(0, 4));
        Assertions.assertInstanceOf(AnswerResult.NoSuchAnswer.class, attempt.answer(0, -1));
        Assertions.assertEquals(0, attempt.questionIndex());
    }

    @Test
    void aPoolDrawsThatManyDistinctQuestions() {
        Attempt attempt = attempt(Exams.pooled(Exams.questions(30), 10, false));
        Assertions.assertEquals(10, attempt.questionCount());
        Set<String> prompts = new HashSet<>();
        for (int i = 0; i < 10; i++) {
            prompts.add(attempt.currentQuestion().orElseThrow().prompt());
            attempt.answer(i, 0);
        }
        Assertions.assertEquals(10, prompts.size());
    }

    @Test
    void shuffledAnswersKeepTheCorrectAnswerWithItsText() {
        Attempt attempt = attempt(Exams.pooled(Exams.questions(20), 0, true));
        boolean anyMoved = false;
        for (int i = 0; i < 20; i++) {
            ShownQuestion shown = attempt.currentQuestion().orElseThrow();
            int original = Integer.parseInt(shown.prompt().substring("Question ".length()));
            Assertions.assertEquals("q" + original + "a" + (original % 4), shown.answers().get(shown.correct()));
            anyMoved |= !shown.answers().equals(List.of("q" + original + "a0", "q" + original + "a1",
                    "q" + original + "a2", "q" + original + "a3"));
            attempt.answer(i, shown.correct());
        }
        Assertions.assertTrue(anyMoved, "twenty questions and none shuffled");
        Assertions.assertEquals(1.0, attempt.score(), 1e-9);
    }

    @Test
    void aPinnedQuestionKeepsItsOrderWhenTheExamShuffles() {
        Question pinned = new Question("Pinned", List.of("A", "B", "C", "All of the above"), 3, false);
        Attempt attempt = attempt(Exams.pooled(List.of(pinned), 0, true));
        Assertions.assertEquals(pinned.answers(), attempt.currentQuestion().orElseThrow().answers());
    }

    @Test
    void aTimeLimitSetsTheDeadlineAndNoLimitSetsNone() {
        Attempt timed = attempt(Exams.timed(600));
        Assertions.assertEquals(NOW.plus(Duration.ofSeconds(600)), timed.deadline().orElseThrow());
        Assertions.assertFalse(timed.expired(NOW.plusSeconds(599)));
        Assertions.assertTrue(timed.expired(NOW.plusSeconds(600)));
        Attempt untimed = attempt(Exams.timed(0));
        Assertions.assertTrue(untimed.deadline().isEmpty());
        Assertions.assertEquals(Optional.of(Duration.ofSeconds(590)), timed.timeLeft(NOW.plusSeconds(10)));
        Assertions.assertEquals(Optional.of(Duration.ZERO), timed.timeLeft(NOW.plusSeconds(601)));
        Assertions.assertTrue(untimed.timeLeft(NOW).isEmpty());
        Assertions.assertFalse(untimed.expired(NOW.plus(Duration.ofDays(365))));
    }
}
