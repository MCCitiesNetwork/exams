package com.minecraftcitiesnetwork.exams.hook;

import com.minecraftcitiesnetwork.exams.data.BedrockQuestionForm;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.floodgate.api.FloodgateApi;
import org.jetbrains.annotations.NotNull;

import java.util.function.IntConsumer;

/**
 * Sends forms through Floodgate. Only load this class when the Floodgate plugin is enabled:
 * it refers to Floodgate and Cumulus classes that do not exist otherwise.
 */
public final class FloodgateFormService implements BedrockFormService {

    @NotNull
    private final Plugin plugin;
    @NotNull
    private final FloodgateApi api;

    /**
     * @throws LinkageError if the Floodgate API is missing, so the caller can fall back at startup
     */
    public FloodgateFormService(@NotNull final Plugin plugin) {
        this.plugin = plugin;
        this.api = FloodgateApi.getInstance();
    }

    @Override
    public boolean isBedrockPlayer(@NotNull final Player player) {
        return api.isFloodgatePlayer(player.getUniqueId());
    }

    @Override
    public void sendQuestion(
            @NotNull final Player player,
            @NotNull final BedrockQuestionForm form,
            @NotNull final IntConsumer onAnswer
    ) {
        final SimpleForm.Builder builder = SimpleForm.builder()
                .title(form.title())
                .content(form.content());
        form.buttons().forEach(builder::button);
        // Floodgate does not promise which thread runs this handler; exam state belongs to the main thread.
        builder.validResultHandler(response -> {
            final int answer = response.clickedButtonId();
            plugin.getServer().getScheduler().runTask(plugin, () -> onAnswer.accept(answer));
        });
        api.sendForm(player.getUniqueId(), builder);
    }

}
