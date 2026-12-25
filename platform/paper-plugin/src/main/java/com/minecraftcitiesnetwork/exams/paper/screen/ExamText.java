package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.core.exam.AnswerLetters;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;

/**
 * Text from an exam file: its name, questions and answers. Operators may format it with
 * MiniMessage's standard tags. It is parsed with none of the messages' placeholders, so an answer
 * such as {@code /realty create <name>} shows as written, and the result goes into a message with
 * {@code MessageContainer.markup}, where nothing in it is parsed again.
 */
public final class ExamText {

    /** Strict, so it closes each colour it opens and none runs into the text after the value. */
    private static final MiniMessage VALUES = MiniMessage.builder().strict(true).build();

    private ExamText() {
    }

    public static @NotNull Component of(@NotNull String text) {
        return of(text, TagResolver.empty());
    }

    /** The question with the placeholders in its prompt and answers filled. */
    static @NotNull ShownQuestion fill(@NotNull ShownQuestion question, @NotNull UnaryOperator<String> placeholders) {
        return new ShownQuestion(question.index(), fill(question.prompt(), placeholders),
                question.answers().stream().map(answer -> fill(answer, placeholders)).toList(), question.correct());
    }

    /**
     * Fills the {@code %...%} placeholders in an exam's text, before it is parsed. A value is shown
     * as it is, with its section-sign colours: a player may have chosen it, so tags in it do nothing.
     *
     * @param placeholders gives a {@code %name%} its value, or hands it back when it has none
     */
    static @NotNull String fill(@NotNull String text, @NotNull UnaryOperator<String> placeholders) {
        StringBuilder filled = new StringBuilder();
        int from = 0;
        for (int start = text.indexOf('%'); start >= 0; start = text.indexOf('%', from)) {
            int end = text.indexOf('%', start + 1);
            if (end < 0) {
                break;
            }
            String placeholder = text.substring(start, end + 1);
            String value = placeholders.apply(placeholder);
            filled.append(text, from, start);
            if (value.equals(placeholder)) {
                // Not one: "50% of %player_name%" has its first at the second sign.
                filled.append('%');
                from = start + 1;
            } else {
                filled.append(VALUES.serialize(LegacyComponentSerializer.legacySection().deserialize(value)));
                from = end + 1;
            }
        }
        return filled.append(text, from, text.length()).toString();
    }

    /** With {@code resolvers} only: for an exam file's own messages, which may use the values they are given. */
    public static @NotNull Component of(@NotNull String text, @NotNull TagResolver resolvers) {
        try {
            return MiniMessage.miniMessage().deserialize(text, resolvers);
        } catch (ParsingException ex) {
            return Component.text(text);
        }
    }

    /** {@code <exam>}: the exam's name. */
    public static @NotNull TagResolver name(@NotNull ExamDefinition exam) {
        return MessageContainer.markup("exam", of(exam.name()));
    }

    /** {@code <exam>}: the exam's name, or its id when no loaded exam has it. */
    public static @NotNull TagResolver name(@NotNull String examId, @NotNull Map<String, ExamDefinition> exams) {
        return MessageContainer.markup("exam", nameOf(examId, exams));
    }

    public static @NotNull Component nameOf(@NotNull String examId, @NotNull Map<String, ExamDefinition> exams) {
        ExamDefinition exam = exams.get(examId);
        return exam == null ? Component.text(examId) : of(exam.name());
    }

    /** {@code <exam>}, {@code <index>} and {@code <count>}: a question screen's title. */
    static @NotNull TagResolver title(@NotNull Component examName, @NotNull ShownQuestion question, int count) {
        return TagResolver.resolver(MessageContainer.markup("exam", examName),
                MessageContainer.value("index", String.valueOf(question.index() + 1)),
                MessageContainer.value("count", String.valueOf(count)));
    }

    /** {@code <letter>} and {@code <answer>}: one answer as shown. */
    static @NotNull TagResolver answer(int index, @NotNull String text) {
        return TagResolver.resolver(MessageContainer.value("letter", String.valueOf(AnswerLetters.letter(index))),
                MessageContainer.markup("answer", of(text)));
    }
}
