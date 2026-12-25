package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.time.Duration;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/** A length of time in the words of messages.yml: the largest unit it reaches and the next one or two. */
public final class Durations {

    private Durations() {
    }

    /** Part seconds round up, so a wait that has not ended never reads as zero. */
    public static long wholeSeconds(@NotNull Duration duration) {
        return duration.getSeconds() + (duration.getNano() > 0 ? 1 : 0);
    }

    /** Rounds part seconds up, as {@link #wholeSeconds} does. */
    public static @NotNull Component format(@NotNull MessageContainer messages, @NotNull Duration duration) {
        long total = wholeSeconds(duration);
        long days = total / 86_400;
        long hours = total % 86_400 / 3600;
        long minutes = total % 3600 / 60;
        long seconds = total % 60;
        String key;
        if (days > 0) {
            key = MessageKeys.DURATION_DAYS;
        } else if (hours > 0) {
            key = MessageKeys.DURATION_HOURS;
        } else if (minutes > 0) {
            key = MessageKeys.DURATION_MINUTES;
        } else {
            key = MessageKeys.DURATION_SECONDS;
        }
        return messages.messageFor(key,
                MessageContainer.value("days", String.valueOf(days)),
                MessageContainer.value("hours", String.valueOf(hours)),
                MessageContainer.value("minutes", String.valueOf(minutes)),
                MessageContainer.value("seconds", String.valueOf(seconds)));
    }
}
