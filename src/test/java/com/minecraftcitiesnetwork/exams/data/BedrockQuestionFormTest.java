package com.minecraftcitiesnetwork.exams.data;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BedrockQuestionFormTest {

    private static final UnaryOperator<String> NO_PLACEHOLDERS = UnaryOperator.identity();

    private static BedrockFormTemplates templates(final int buttonMaxLength) {
        return templates("{choice_letter} » {choice_text}", null, buttonMaxLength);
    }

    private static BedrockFormTemplates templates(final String button, final String footer, final int buttonMaxLength) {
        return new BedrockFormTemplates(
                "{exam_name} {question_index}/{question_count}",
                "<yellow>{question_prompt}",
                "{choice_letter} » {choice_text}",
                button,
                footer,
                buttonMaxLength
        );
    }

    @Test
    void shortAnswersGoOnTheButtonsAndStayOutOfTheContent() {
        final Question question = Question.of("Who signs treaties?", List.of("The President", "The Senate"));

        final BedrockQuestionForm form =
                BedrockQuestionForm.build(templates(60), "Constitutional", question, 0, 5, NO_PLACEHOLDERS);

        assertEquals(List.of("A » The President", "B » The Senate"), form.buttons());
        assertEquals("§eWho signs treaties?", form.content());
    }

    @Test
    void titleShowsExamNameAndOneBasedProgress() {
        final Question question = Question.of("Q", List.of("Yes", "No"));

        final BedrockQuestionForm form =
                BedrockQuestionForm.build(templates(60), "Constitutional", question, 2, 5, NO_PLACEHOLDERS);

        assertEquals("Constitutional 3/5", form.title());
    }

    @Test
    void labelExactlyAtTheLimitStaysOnTheButton() {
        // "A » " is 4 characters, so a 6 character answer gives a 10 character label.
        final Question question = Question.of("Q", List.of("123456", "No"));

        final BedrockQuestionForm form =
                BedrockQuestionForm.build(templates(10), "Exam", question, 0, 1, NO_PLACEHOLDERS);

        assertEquals(List.of("A » 123456", "B » No"), form.buttons());
    }

    @Test
    void oneLabelOverTheLimitMovesEveryAnswerIntoTheContent() {
        final Question question = Question.of("Q", List.of("1234567", "No"));

        final BedrockQuestionForm form =
                BedrockQuestionForm.build(templates(10), "Exam", question, 0, 1, NO_PLACEHOLDERS);

        assertEquals(List.of("A", "B"), form.buttons());
        assertTrue(form.content().contains("A » 1234567"), form.content());
        assertTrue(form.content().contains("B » No"), form.content());
    }

    @Test
    void colourCodesDoNotCountTowardsTheLimit() {
        final BedrockFormTemplates coloured = templates("<gold>{choice_letter}</gold> » {choice_text}", null, 10);
        final Question question = Question.of("Q", List.of("123456"));

        final BedrockQuestionForm form =
                BedrockQuestionForm.build(coloured, "Exam", question, 0, 1, NO_PLACEHOLDERS);

        assertEquals(1, form.buttons().size());
        assertTrue(form.buttons().get(0).endsWith("» 123456"), form.buttons().get(0));
    }

    @Test
    void footerIsAppendedToTheContent() {
        final BedrockFormTemplates withFooter = templates("{choice_text}", "Reopen with /exams show", 60);
        final Question question = Question.of("Q", List.of("Yes"));

        final BedrockQuestionForm form =
                BedrockQuestionForm.build(withFooter, "Exam", question, 0, 1, NO_PLACEHOLDERS);

        assertTrue(form.content().startsWith("§eQ"), form.content());
        assertTrue(form.content().endsWith("Reopen with /exams show"), form.content());
        assertFalse(form.content().contains("Yes"), form.content());
    }

    @Test
    void placeholdersAreAppliedToEveryPart() {
        final Question question = Question.of("Hello %name%", List.of("%name%"));
        final UnaryOperator<String> placeholders = text -> text.replace("%name%", "Steve");

        final BedrockQuestionForm form =
                BedrockQuestionForm.build(templates(60), "%name%", question, 0, 1, placeholders);

        assertEquals("Steve 1/1", form.title());
        assertEquals("§eHello Steve", form.content());
        assertEquals(List.of("A » Steve"), form.buttons());
    }

}
