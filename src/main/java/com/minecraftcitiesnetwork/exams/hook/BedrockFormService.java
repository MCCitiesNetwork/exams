package com.minecraftcitiesnetwork.exams.hook;

import com.minecraftcitiesnetwork.exams.data.BedrockQuestionForm;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.function.IntConsumer;

/**
 * Shows exam questions as native forms to players on Minecraft: Bedrock Edition.
 */
public interface BedrockFormService {

    /** Used when Floodgate is not installed: nobody counts as a Bedrock player. */
    @NotNull
    BedrockFormService NONE = new BedrockFormService() {
        @Override
        public boolean isBedrockPlayer(@NotNull final Player player) {
            return false;
        }

        @Override
        public void sendQuestion(
                @NotNull final Player player,
                @NotNull final BedrockQuestionForm form,
                @NotNull final IntConsumer onAnswer
        ) {
            throw new UnsupportedOperationException("Bedrock forms need Floodgate");
        }
    };

    boolean isBedrockPlayer(@NotNull Player player);

    /**
     * Sends the form. Closing the form without choosing does nothing.
     *
     * @param onAnswer receives the zero-based index of the chosen answer, on the server main thread
     */
    void sendQuestion(@NotNull Player player, @NotNull BedrockQuestionForm form, @NotNull IntConsumer onAnswer);

}
