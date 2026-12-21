package com.minecraftcitiesnetwork.exams.paper.screen;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import org.jetbrains.annotations.NotNull;

/**
 * Text from an exam file: its name, questions and answers. Operators may format it with
 * MiniMessage's standard tags. It is parsed with none of the messages' placeholders, so an answer
 * such as {@code /realty create <name>} shows as written, and the result goes into a message with
 * {@code MessageContainer.markup}, where nothing in it is parsed again.
 */
public final class ExamText {

    private ExamText() {
    }

    public static @NotNull Component of(@NotNull String text) {
        try {
            return MiniMessage.miniMessage().deserialize(text);
        } catch (ParsingException ex) {
            return Component.text(text);
        }
    }
}
