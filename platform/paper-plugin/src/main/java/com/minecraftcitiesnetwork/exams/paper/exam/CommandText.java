package com.minecraftcitiesnetwork.exams.paper.exam;

import java.util.UUID;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.NotNull;

/** A take_cmds or pass_cmds line, ready for the console. */
public final class CommandText {

    private CommandText() {
    }

    /**
     * Fills PlaceholderAPI's placeholders first, then {@code %player_name%} and {@code %player_uuid%}
     * for servers without PlaceholderAPI or its player expansion, which 1.x left unfilled.
     */
    public static @NotNull String fill(@NotNull String command, @NotNull String playerName, @NotNull UUID player,
                                       @NotNull UnaryOperator<String> placeholders) {
        String filled = placeholders.apply(command)
                .replace("%player_name%", playerName)
                .replace("%player_uuid%", player.toString())
                .trim();
        return filled.startsWith("/") ? filled.substring(1) : filled;
    }
}
