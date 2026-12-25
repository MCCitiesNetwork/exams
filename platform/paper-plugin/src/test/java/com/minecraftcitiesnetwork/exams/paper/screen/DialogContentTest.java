package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DialogContentTest {

    private static final ShownQuestion QUESTION = new ShownQuestion(1, "Which side?", List.of("Left", "Right <name>"), 0);

    private static DialogContent build(Optional<Duration> timeLeft) {
        return DialogContent.build(TestMessages.shipped(), Component.text("Driving"), QUESTION, 4, timeLeft);
    }

    @Test
    void titleShowsTheExamAndOneBasedProgress() {
        Assertions.assertEquals("Driving - Question 2 / 4", TestMessages.text(build(Optional.empty()).title()));
    }

    @Test
    void bodyHasThePromptAndEveryAnswerByLetter() {
        String body = TestMessages.text(build(Optional.empty()).body());
        Assertions.assertTrue(body.contains("Which side?"), body);
        Assertions.assertTrue(body.contains("A » Left"), body);
        Assertions.assertTrue(body.contains("B » Right <name>"), body);
        Assertions.assertFalse(body.contains("Time left"), body);
    }

    @Test
    void oneButtonPerAnswerKeyedToThisQuestion() {
        DialogContent content = build(Optional.empty());
        Assertions.assertEquals(List.of("A", "B"), content.answers().stream().map(a -> TestMessages.text(a.label())).toList());
        Assertions.assertEquals(DialogClickKeys.answer(1, 1), content.answers().get(1).key());
    }

    @Test
    void aTimeLimitShowsTheTimeLeft() {
        String body = TestMessages.text(build(Optional.of(Duration.ofSeconds(90))).body());
        Assertions.assertTrue(body.contains("Time left: 1m 30s"), body);
    }
}
