package com.minecraftcitiesnetwork.exams.data;

import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keys that identify the answer buttons of the exam dialog.
 *
 * <p>A button carries its key to the client and the client sends it back on a click, so the
 * server keeps nothing per dialog. Paper's callback buttons, by contrast, stay registered for
 * hours after the dialog closes (PaperMC/Paper#13236).</p>
 */
public final class DialogClickKeys {

    private static final String NAMESPACE = "exams";

    // At most nine digits, so the value always fits in an int.
    private static final Pattern ANSWER_VALUE = Pattern.compile("answer/(\\d{1,9})/(\\d{1,9})");

    private DialogClickKeys() {
    }

    /**
     * Returns the key of one answer button.
     *
     * @param questionIndex zero-based index of the question the dialog shows
     * @param answerIndex   zero-based index of the answer the button selects
     */
    @NotNull
    public static Key answer(final int questionIndex, final int answerIndex) {
        return Key.key(NAMESPACE, "answer/" + questionIndex + "/" + answerIndex);
    }

    /**
     * Reads an answer click from a key the client sent.
     *
     * @return the click, or empty if the key is not a well-formed answer key of this plugin
     */
    @NotNull
    public static Optional<AnswerClick> parseAnswer(@NotNull final Key key) {
        if (!NAMESPACE.equals(key.namespace())) {
            return Optional.empty();
        }
        final Matcher matcher = ANSWER_VALUE.matcher(key.value());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new AnswerClick(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))));
    }

    /**
     * A click on an answer button.
     *
     * @param questionIndex zero-based index of the question the dialog showed
     * @param answerIndex   zero-based index of the chosen answer
     */
    public record AnswerClick(int questionIndex, int answerIndex) {
    }
}
