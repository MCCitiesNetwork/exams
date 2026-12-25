package com.minecraftcitiesnetwork.exams.paper.i18n;

import com.minecraftcitiesnetwork.exams.core.config.ConfigPaths;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** Puts messages.yml into a {@link MessageContainer}, with the messages an operator has turned off. */
public final class MessageLoading {

    private MessageLoading() {
    }

    /** {@link MessageContainer#load} skips a blank text, and would then show its key in its place. */
    public static void load(@NotNull MessageContainer messages, @NotNull ConfigurationNode file) {
        messages.load(file);
        keepBlank(messages, file);
    }

    private static void keepBlank(@NotNull MessageContainer messages, @NotNull ConfigurationNode node) {
        if (node.isMap()) {
            node.childrenMap().values().forEach(child -> keepBlank(messages, child));
        } else if (node.raw() instanceof String text && text.isBlank()) {
            messages.setMessage(ConfigPaths.dotted(node), text);
        }
    }
}
