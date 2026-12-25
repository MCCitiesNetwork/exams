package com.minecraftcitiesnetwork.exams.paper.screen;

import java.util.function.IntConsumer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Native forms for players on Bedrock Edition, whose clients cannot show the Java dialog. */
public interface BedrockForms {

    boolean isBedrockPlayer(@NotNull Player player);

    /**
     * Sends the form. Closing it without choosing does nothing.
     *
     * @param onAnswer receives the chosen button's index, on the main thread
     */
    void send(@NotNull Player player, @NotNull BedrockQuestionForm form, @NotNull IntConsumer onAnswer);

    /** Closes the form the player has open, if any. */
    void close(@NotNull Player player);
}
