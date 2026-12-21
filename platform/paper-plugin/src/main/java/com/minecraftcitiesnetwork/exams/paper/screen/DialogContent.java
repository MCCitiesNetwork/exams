package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.core.exam.AnswerLetters;
import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.jetbrains.annotations.NotNull;

/**
 * What the question dialog shows, worked out apart from Paper's dialog API so it can be tested
 * without a server. {@link QuestionScreens} turns it into a dialog.
 */
public record DialogContent(@NotNull Component title, @NotNull Component body, @NotNull List<AnswerButton> answers,
                            @NotNull Component answerTooltip, @NotNull Component saveExit,
                            @NotNull Component saveExitTooltip) {

    /** @param key sent back by the client when the button is clicked */
    public record AnswerButton(@NotNull Component label, @NotNull Key key) {
    }

    public DialogContent {
        answers = List.copyOf(answers);
    }

    /** @param timeLeft present when the attempt has a time limit */
    public static @NotNull DialogContent build(@NotNull MessageContainer messages, @NotNull Component examName,
                                               @NotNull ShownQuestion question, int count,
                                               @NotNull Optional<Duration> timeLeft) {
        List<Component> lines = new ArrayList<>();
        lines.add(messages.messageFor(MessageKeys.DIALOG_PROMPT, MessageContainer.markup("question", ExamText.of(question.prompt()))));
        lines.add(Component.empty());
        lines.add(messages.messageFor(MessageKeys.DIALOG_ANSWERS_HEADER));
        List<AnswerButton> buttons = new ArrayList<>();
        for (int i = 0; i < question.answers().size(); i++) {
            String letter = String.valueOf(AnswerLetters.letter(i));
            lines.add(messages.messageFor(MessageKeys.DIALOG_CHOICE, MessageContainer.value("letter", letter),
                    MessageContainer.markup("answer", ExamText.of(question.answers().get(i)))));
            buttons.add(new AnswerButton(messages.messageFor(MessageKeys.DIALOG_ANSWER_BUTTON,
                    MessageContainer.value("letter", letter)), DialogClickKeys.answer(question.index(), i)));
        }
        lines.add(Component.empty());
        timeLeft.ifPresent(left -> lines.add(messages.messageFor(MessageKeys.DIALOG_TIME_LEFT,
                MessageContainer.markup("time", Durations.format(messages, left)))));
        lines.add(messages.messageFor(MessageKeys.DIALOG_FOOTER));
        Component title = messages.messageFor(MessageKeys.DIALOG_TITLE,
                MessageContainer.markup("exam", examName),
                MessageContainer.value("index", String.valueOf(question.index() + 1)),
                MessageContainer.value("count", String.valueOf(count)));
        return new DialogContent(title, Component.join(JoinConfiguration.newlines(), lines),
                buttons, messages.messageFor(MessageKeys.DIALOG_ANSWER_TOOLTIP), messages.messageFor(MessageKeys.DIALOG_SAVE_EXIT),
                messages.messageFor(MessageKeys.DIALOG_SAVE_EXIT_TOOLTIP));
    }
}
