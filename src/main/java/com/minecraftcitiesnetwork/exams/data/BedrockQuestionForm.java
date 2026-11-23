package com.minecraftcitiesnetwork.exams.data;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * The text of one exam question as a Bedrock form: a title, a body and one button per answer.
 * All strings use Bedrock's section-sign colour codes.
 */
public record BedrockQuestionForm(@NotNull String title, @NotNull String content, @NotNull List<String> buttons) {

    /** Ends one part of the body. The reset stops a colour from running into the next part. */
    private static final String PART_BREAK = "§r\n\n";
    private static final String LINE_BREAK = "§r\n";

    public BedrockQuestionForm {
        buttons = List.copyOf(buttons);
    }

    /**
     * Lays out a question for Bedrock.
     *
     * <p>Each button carries its answer, so the player does not match letters to text. Bedrock
     * buttons only fit a short label. If any label is longer than
     * {@link BedrockFormTemplates#buttonMaxLength()}, every answer is listed in the body instead
     * and the buttons show only the letters.</p>
     *
     * @param index        zero-based index of the question
     * @param placeholders applied to each template before it is parsed, for example PlaceholderAPI
     */
    @NotNull
    public static BedrockQuestionForm build(
            @NotNull final BedrockFormTemplates templates,
            @NotNull final String examName,
            @NotNull final Question question,
            final int index,
            final int count,
            @NotNull final UnaryOperator<String> placeholders
    ) {
        final List<String> responses = question.getResponse();
        final boolean answersFitOnButtons = IntStream.range(0, responses.size())
                .mapToObj(i -> parse(choice(templates.button(), i, responses.get(i)), placeholders))
                .allMatch(label -> visibleLength(label) <= templates.buttonMaxLength());
        final String answerTemplate = answersFitOnButtons ? templates.button() : templates.choice();
        final List<String> answers = IntStream.range(0, responses.size())
                .mapToObj(i -> render(choice(answerTemplate, i, responses.get(i)), placeholders))
                .toList();

        final List<String> parts = new ArrayList<>();
        parts.add(render(templates.prompt().replace("{question_prompt}", question.getQuestion()), placeholders));
        final List<String> buttons;
        if (answersFitOnButtons) {
            buttons = answers;
        } else {
            buttons = IntStream.range(0, responses.size()).mapToObj(i -> String.valueOf(letter(i))).toList();
            parts.add(String.join(LINE_BREAK, answers));
        }
        if (templates.footer() != null) {
            parts.add(render(templates.footer(), placeholders));
        }

        final String title = render(
                templates.title()
                        .replace("{exam_name}", examName)
                        .replace("{question_index}", String.valueOf(index + 1))
                        .replace("{question_count}", String.valueOf(count)),
                placeholders
        );
        return new BedrockQuestionForm(title, String.join(PART_BREAK, parts), buttons);
    }

    @NotNull
    private static String choice(@NotNull final String template, final int index, @NotNull final String text) {
        return template
                .replace("{choice_letter}", String.valueOf(letter(index)))
                .replace("{choice_text}", text);
    }

    private static char letter(final int index) {
        return (char) ('A' + index);
    }

    @NotNull
    private static Component parse(@NotNull final String template, @NotNull final UnaryOperator<String> placeholders) {
        return MiniMessage.miniMessage().deserialize(placeholders.apply(template));
    }

    /** Fills in placeholders, parses MiniMessage and returns text with Bedrock colour codes. */
    @NotNull
    private static String render(@NotNull final String template, @NotNull final UnaryOperator<String> placeholders) {
        return LegacyComponentSerializer.legacySection().serialize(parse(template, placeholders));
    }

    private static int visibleLength(@NotNull final Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component).length();
    }

}
