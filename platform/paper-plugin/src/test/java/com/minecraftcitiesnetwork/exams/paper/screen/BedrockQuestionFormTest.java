package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class BedrockQuestionFormTest {

    private final MessageContainer messages = plainButtons();

    private static MessageContainer plainButtons() {
        MessageContainer messages = TestMessages.shipped();
        messages.setMessage(MessageKeys.BEDROCK_FOOTER, "");
        return messages;
    }

    private BedrockQuestionForm build(int buttonMaxLength, ShownQuestion question, int count) {
        return BedrockQuestionForm.build(this.messages, buttonMaxLength, Component.text("Constitutional"), question, count);
    }

    private static ShownQuestion question(int index, String prompt, String... answers) {
        return new ShownQuestion(index, prompt, List.of(answers), 0);
    }

    @Test
    void shortAnswersGoOnTheButtonsAndStayOutOfTheContent() {
        BedrockQuestionForm form = build(60, question(0, "Who signs treaties?", "The President", "The Senate"), 5);
        Assertions.assertEquals(List.of("A » The President", "B » The Senate"), form.buttons());
        Assertions.assertEquals("§eWho signs treaties?", form.content());
    }

    @Test
    void titleShowsExamNameAndOneBasedProgress() {
        Assertions.assertEquals("Constitutional 3/5", build(60, question(2, "Q", "Yes", "No"), 5).title());
    }

    @Test
    void labelExactlyAtTheLimitStaysOnTheButton() {
        // "A » " is 4 characters, so a 6 character answer gives a 10 character label.
        Assertions.assertEquals(List.of("A » 123456", "B » No"), build(10, question(0, "Q", "123456", "No"), 1).buttons());
    }

    @Test
    void oneLabelOverTheLimitMovesEveryAnswerIntoTheContent() {
        BedrockQuestionForm form = build(10, question(0, "Q", "1234567", "No"), 1);
        Assertions.assertEquals(List.of("A", "B"), form.buttons());
        String visible = form.content().replaceAll("§.", "");
        Assertions.assertTrue(visible.contains("A » 1234567"), visible);
        Assertions.assertTrue(visible.contains("B » No"), visible);
    }

    @Test
    void colourCodesDoNotCountTowardsTheLimit() {
        this.messages.setMessage(MessageKeys.BEDROCK_BUTTON, "<gold><letter></gold> » <answer>");
        BedrockQuestionForm form = build(10, question(0, "Q", "123456"), 1);
        Assertions.assertTrue(form.buttons().getFirst().endsWith("» 123456"), form.buttons().getFirst());
    }

    @Test
    void footerIsAppendedToTheContentUnlessBlank() {
        this.messages.setMessage(MessageKeys.BEDROCK_FOOTER, "Reopen with /exams show");
        BedrockQuestionForm form = build(60, question(0, "Q", "Yes"), 1);
        Assertions.assertTrue(form.content().startsWith("§eQ"), form.content());
        Assertions.assertTrue(form.content().endsWith("Reopen with /exams show"), form.content());
        Assertions.assertFalse(form.content().contains("Yes"), form.content());
    }

    @Test
    void examTextThatLooksLikeATagIsShownAsWritten() {
        BedrockQuestionForm form = build(60, question(0, "Which finds <item>?", "/find <item>"), 1);
        Assertions.assertEquals("§eWhich finds <item>?", form.content());
        Assertions.assertEquals(List.of("A » /find <item>"), form.buttons());
    }
}
