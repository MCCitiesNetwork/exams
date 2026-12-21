package com.minecraftcitiesnetwork.exams.core.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SavedAttemptTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private static Attempt started(ExamDefinition exam) {
        return new AttemptFactory(new Random(7)).create(exam, PLAYER, NOW);
    }

    private static void answerRight(Attempt attempt) {
        attempt.answer(attempt.questionIndex(), attempt.currentQuestion().orElseThrow().correct());
    }

    private static void answerWrong(Attempt attempt) {
        ShownQuestion shown = attempt.currentQuestion().orElseThrow();
        attempt.answer(attempt.questionIndex(), (shown.correct() + 1) % shown.answers().size());
    }

    // ---- the draw as text ----

    @Test
    void aDrawIsWrittenAsPositionsAndAnswerOrdersAndReadBack() {
        List<DrawnQuestion> draw = List.of(new DrawnQuestion(3, List.of(1, 0, 2)), new DrawnQuestion(5, List.of(0, 1)));
        Assertions.assertEquals("3:1,0,2;5:0,1", DrawCodec.encode(draw));
        Assertions.assertEquals(draw, DrawCodec.decode("3:1,0,2;5:0,1"));
    }

    @Test
    void textThatIsNotADrawIsRefused() {
        for (String broken : List.of("", "3", "3:", ":1", "a:1", "3:1,,2", "3:1;", "-1:0", "3:-1", "3:1,x")) {
            Assertions.assertThrows(IllegalArgumentException.class, () -> DrawCodec.decode(broken), broken);
        }
    }

    // ---- the fingerprint ----

    @Test
    void theFingerprintIsTheSameForTheSameQuestionsAndPassMark() {
        ExamDefinition exam = Exams.exam(Exams.questions(3), 75);
        Assertions.assertEquals(ExamFingerprint.of(exam), ExamFingerprint.of(Exams.exam(Exams.questions(3), 75)));
    }

    @Test
    void theFingerprintChangesWithAQuestionAnAnswerTheRightAnswerOrThePassMark() {
        List<Question> questions = Exams.questions(2);
        String original = ExamFingerprint.of(Exams.exam(questions, 75));
        Question first = questions.getFirst();
        List<List<Question>> edits = List.of(
                List.of(new Question("Reworded", first.answers(), first.correct(), first.shuffle()), questions.get(1)),
                List.of(new Question(first.prompt(), List.of("x", "q0a1", "q0a2", "q0a3"), first.correct(), first.shuffle()),
                        questions.get(1)),
                List.of(new Question(first.prompt(), first.answers(), 3, first.shuffle()), questions.get(1)),
                List.of(questions.get(1), first),
                List.of(first));
        for (List<Question> edited : edits) {
            Assertions.assertNotEquals(original, ExamFingerprint.of(Exams.exam(edited, 75)));
        }
        Assertions.assertNotEquals(original, ExamFingerprint.of(Exams.exam(questions, 80)));
    }

    @Test
    void theFingerprintIgnoresWhatDoesNotChangeTheQuestions() {
        List<Question> questions = Exams.questions(4);
        String original = ExamFingerprint.of(Exams.exam(questions, 79));
        // A different name, fee, pool size and shuffling: the questions a player was answering mean the same.
        Assertions.assertEquals(original, ExamFingerprint.of(Exams.pooled(questions, 2, true)));
        Assertions.assertEquals(original, ExamFingerprint.of(new ExamDefinition("other", "Another Name", 12, 79, List.of(),
                List.of(), true, "Gov", 0, false, 60, 30, Rewards.EMPTY, List.of("take"), List.of("pass"), questions)));
    }

    // ---- restoring ----

    @Test
    void anAttemptRestoredFromItsDrawShowsTheSameQuestionsAndKeepsItsProgress() {
        ExamDefinition exam = Exams.pooled(Exams.questions(6), 4, true);
        Attempt original = started(exam);
        answerRight(original);
        answerWrong(original);
        Instant deadline = NOW.plusSeconds(90);

        Attempt restored = new AttemptFactory(new Random(99)).restore(exam, PLAYER, original.draw(),
                original.questionIndex(), original.correctAnswers(), original.started(), deadline);

        Assertions.assertEquals(original.draw(), restored.draw());
        Assertions.assertEquals(2, restored.questionIndex());
        Assertions.assertEquals(1, restored.correctAnswers());
        Assertions.assertEquals(original.currentQuestion(), restored.currentQuestion());
        Assertions.assertEquals(original.started(), restored.started());
        Assertions.assertEquals(deadline, restored.deadline().orElseThrow());
        answerRight(original);
        answerRight(restored);
        Assertions.assertEquals(original.score(), restored.score(), 1e-9);
    }

    @Test
    void aDrawThatDoesNotFitTheExamIsRefused() {
        ExamDefinition exam = Exams.exam(Exams.questions(2), 50);
        List<List<DrawnQuestion>> misfits = List.of(
                List.of(new DrawnQuestion(2, List.of(0, 1, 2, 3))),
                List.of(new DrawnQuestion(0, List.of(0, 1, 2))),
                List.of(new DrawnQuestion(0, List.of(0, 1, 2, 2))),
                List.of(new DrawnQuestion(0, List.of(0, 1, 2, 4))),
                List.of());
        AttemptFactory factory = new AttemptFactory(new Random(1));
        for (List<DrawnQuestion> draw : misfits) {
            Assertions.assertThrows(IllegalArgumentException.class,
                    () -> factory.restore(exam, PLAYER, draw, 0, 0, NOW, null), draw.toString());
        }
        List<DrawnQuestion> fits = List.of(new DrawnQuestion(0, List.of(0, 1, 2, 3)));
        Assertions.assertThrows(IllegalArgumentException.class, () -> factory.restore(exam, PLAYER, fits, 2, 0, NOW, null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> factory.restore(exam, PLAYER, fits, 1, 2, NOW, null));
    }

    // ---- the saved snapshot ----

    @Test
    void aSavedAttemptKeepsWhatResumingNeedsWithTheTimeLeftAtSaving() {
        ExamDefinition exam = new ExamDefinition("driver", "Drivers Licence", 50, 50, List.of(), List.of(), false, "Gov",
                0, true, 0, 120, Rewards.EMPTY, List.of(), List.of(), Exams.questions(2));
        Attempt attempt = started(exam);
        answerRight(attempt);

        SavedAttempt saved = SavedAttempt.of(attempt, 50, NOW.plusSeconds(30));

        Assertions.assertEquals(PLAYER, saved.playerId());
        Assertions.assertEquals("driver", saved.examId());
        Assertions.assertEquals("Drivers Licence", saved.examName());
        Assertions.assertEquals(ExamFingerprint.of(exam), saved.fingerprint());
        Assertions.assertEquals("Gov", saved.feeAccount());
        Assertions.assertEquals(50, saved.fee());
        Assertions.assertEquals(attempt.draw(), saved.draw());
        Assertions.assertEquals(1, saved.questionIndex());
        Assertions.assertEquals(1, saved.correctAnswers());
        Assertions.assertEquals(2, saved.questionCount());
        Assertions.assertEquals(0.5, saved.score(), 1e-9);
        Assertions.assertTrue(saved.passed());
        Assertions.assertEquals(NOW, saved.started());
        Assertions.assertEquals(Duration.ofSeconds(90), saved.timeLeft());
        Assertions.assertNull(SavedAttempt.of(started(Exams.exam(Exams.questions(2), 50)), 0, NOW).timeLeft());
    }

    @Test
    void aSavedAttemptRefusesProgressItsDrawCannotHold() {
        List<DrawnQuestion> draw = new ArrayList<>(List.of(new DrawnQuestion(0, List.of(0, 1))));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new SavedAttempt(PLAYER, "driver", "D", "f", null, 0,
                50, draw, 2, 0, NOW, null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new SavedAttempt(PLAYER, "driver", "D", "f", null, 0,
                50, draw, 1, 2, NOW, null));
    }
}
