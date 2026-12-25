package com.minecraftcitiesnetwork.exams.paper.screen;

import java.util.function.IntConsumer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Without Floodgate, nobody counts as a Bedrock player and everyone gets the dialog. */
public final class NoBedrockForms implements BedrockForms {

    @Override
    public boolean isBedrockPlayer(@NotNull Player player) {
        return false;
    }

    @Override
    public void send(@NotNull Player player, @NotNull BedrockQuestionForm form, @NotNull IntConsumer onAnswer) {
        throw new UnsupportedOperationException("Bedrock forms need Floodgate");
    }

    @Override
    public void close(@NotNull Player player) {
        throw new UnsupportedOperationException("Bedrock forms need Floodgate");
    }
}
