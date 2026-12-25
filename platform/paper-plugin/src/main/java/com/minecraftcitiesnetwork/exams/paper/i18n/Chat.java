package com.minecraftcitiesnetwork.exams.paper.i18n;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/** Every chat message Exams sends goes through here, so that one an operator turned off is not sent. */
public final class Chat {

    private Chat() {
    }

    /** Sends a message, unless it is {@code ''} in messages.yml: that would show as an empty line. */
    public static void send(@NotNull Audience audience, @NotNull Component message) {
        if (!message.equals(Component.empty())) {
            audience.sendMessage(message);
        }
    }
}
