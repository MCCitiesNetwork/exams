package com.minecraftcitiesnetwork.exams.paper.screen;

import java.util.concurrent.Executor;
import java.util.function.IntConsumer;
import org.bukkit.entity.Player;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.floodgate.api.FloodgateApi;
import org.jetbrains.annotations.NotNull;

/**
 * Forms through Floodgate. Only this class names Floodgate and Cumulus types: create it only when
 * Floodgate is enabled, and catch {@link LinkageError}.
 */
public final class FloodgateForms implements BedrockForms {

    private final FloodgateApi api;
    private final Executor mainThread;

    /** Returns the interface type, so callers never name a Floodgate class. */
    public static @NotNull BedrockForms create(@NotNull Executor mainThread) {
        return new FloodgateForms(mainThread);
    }

    private FloodgateForms(@NotNull Executor mainThread) {
        this.api = FloodgateApi.getInstance();
        this.mainThread = mainThread;
    }

    @Override
    public boolean isBedrockPlayer(@NotNull Player player) {
        return this.api.isFloodgatePlayer(player.getUniqueId());
    }

    @Override
    public void send(@NotNull Player player, @NotNull BedrockQuestionForm form, @NotNull IntConsumer onAnswer) {
        SimpleForm.Builder builder = SimpleForm.builder().title(form.title()).content(form.content());
        form.buttons().forEach(builder::button);
        // Floodgate does not promise which thread runs this; exam state belongs to the main thread.
        builder.validResultHandler(response -> this.mainThread.execute(() -> onAnswer.accept(response.clickedButtonId())));
        this.api.sendForm(player.getUniqueId(), builder);
    }

    @Override
    public void close(@NotNull Player player) {
        try {
            this.api.closeForm(player.getUniqueId());
        } catch (LinkageError ex) {
            // A Floodgate from before closeForm. The form stays open, which must not stop the exam ending.
        }
    }
}
