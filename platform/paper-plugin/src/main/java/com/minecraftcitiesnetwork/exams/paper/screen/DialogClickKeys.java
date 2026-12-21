package com.minecraftcitiesnetwork.exams.paper.screen;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;

/**
 * Keys that identify the answer buttons of the question dialog. A button carries its key to the
 * client, which sends it back on a click, so the server keeps nothing per dialog. Paper's callback
 * buttons instead stay registered for hours after the dialog closes (PaperMC/Paper#13236).
 */
public final class DialogClickKeys {

    private static final String NAMESPACE = "exams";
    // At most nine digits, so the value always fits in an int.
    private static final Pattern ANSWER_VALUE = Pattern.compile("answer/(\\d{1,9})/(\\d{1,9})");

    /**
     * @param questionIndex zero-based index of the question the dialog showed
     * @param answerIndex   zero-based index of the answer as shown
     */
    public record AnswerClick(int questionIndex, int answerIndex) {
    }

    private DialogClickKeys() {
    }

    public static @NotNull Key answer(int questionIndex, int answerIndex) {
        return Key.key(NAMESPACE, "answer/" + questionIndex + "/" + answerIndex);
    }

    /** @return empty when the key is not a well-formed answer key of this plugin; the client chooses what it sends */
    public static @NotNull Optional<AnswerClick> parseAnswer(@NotNull Key key) {
        if (!NAMESPACE.equals(key.namespace())) {
            return Optional.empty();
        }
        Matcher matcher = ANSWER_VALUE.matcher(key.value());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new AnswerClick(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))));
    }
}
