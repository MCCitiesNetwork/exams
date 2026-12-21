package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.core.exam.AnswerLetters;
import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

/**
 * One question as a Bedrock form: a title, a body and a button per answer, in Bedrock's
 * section-sign colour codes.
 */
public record BedrockQuestionForm(@NotNull String title, @NotNull String content, @NotNull List<String> buttons) {

    /** Ends one part of the body. The reset stops a colour running into the next part. */
    private static final String PART_BREAK = "§r\n\n";
    private static final String LINE_BREAK = "§r\n";

    public BedrockQuestionForm {
        buttons = List.copyOf(buttons);
    }

    /**
     * Each button carries its answer, so the player does not match letters to text. Bedrock buttons
     * only fit a short label: if any is longer than {@code buttonMaxLength} visible characters, the
     * answers are listed in the body and the buttons show only their letters.
     */
    public static @NotNull BedrockQuestionForm build(@NotNull MessageContainer messages, int buttonMaxLength,
                                                     @NotNull Component examName, @NotNull ShownQuestion question,
                                                     int count) {
        List<String> answers = question.answers();
        List<Component> labels = IntStream.range(0, answers.size())
                .mapToObj(i -> answer(messages, MessageKeys.BEDROCK_BUTTON, i, answers.get(i)))
                .toList();
        boolean fitOnButtons = labels.stream()
                .allMatch(label -> PlainTextComponentSerializer.plainText().serialize(label).length() <= buttonMaxLength);

        List<String> parts = new ArrayList<>();
        parts.add(legacy(messages.messageFor(MessageKeys.BEDROCK_PROMPT,
                MessageContainer.markup("question", ExamText.of(question.prompt())))));
        List<String> buttons;
        if (fitOnButtons) {
            buttons = labels.stream().map(BedrockQuestionForm::legacy).toList();
        } else {
            buttons = IntStream.range(0, answers.size()).mapToObj(i -> String.valueOf(AnswerLetters.letter(i))).toList();
            parts.add(String.join(LINE_BREAK, IntStream.range(0, answers.size())
                    .mapToObj(i -> legacy(answer(messages, MessageKeys.BEDROCK_CHOICE, i, answers.get(i))))
                    .toList()));
        }
        String footer = legacy(messages.messageFor(MessageKeys.BEDROCK_FOOTER));
        if (!footer.isBlank()) {
            parts.add(footer);
        }
        String title = legacy(messages.messageFor(MessageKeys.BEDROCK_TITLE,
                MessageContainer.markup("exam", examName),
                MessageContainer.value("index", String.valueOf(question.index() + 1)),
                MessageContainer.value("count", String.valueOf(count))));
        return new BedrockQuestionForm(title, String.join(PART_BREAK, parts), buttons);
    }

    private static @NotNull Component answer(@NotNull MessageContainer messages, @NotNull String key, int index,
                                             @NotNull String text) {
        return messages.messageFor(key,
                MessageContainer.value("letter", String.valueOf(AnswerLetters.letter(index))),
                MessageContainer.markup("answer", ExamText.of(text)));
    }

    private static @NotNull String legacy(@NotNull Component component) {
        return LegacyComponentSerializer.legacySection().serialize(component);
    }
}
