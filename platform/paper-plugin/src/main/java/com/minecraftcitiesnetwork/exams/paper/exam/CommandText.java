package com.minecraftcitiesnetwork.exams.paper.exam;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/** An exam's take_cmds and pass_cmds, and the player's values in them and in the exam's text. */
public final class CommandText {

    private CommandText() {
    }

    /**
     * Fills and runs each line. One that fails is logged and must not stop the rest, which may grant
     * what the player earned.
     *
     * @param fill     {@link #fill}, for the player; may throw, as a placeholder's plugin can
     * @param dispatch runs a line as the console; false when no command answered
     */
    static void runAll(@NotNull List<String> commands, @NotNull UnaryOperator<String> fill, @NotNull Predicate<String> dispatch,
                       @NotNull Logger logger) {
        for (String command : commands) {
            String line = command;
            try {
                line = fill.apply(command);
                if (!dispatch.test(line)) {
                    logger.warning("No command answered an exam command: " + line);
                }
            } catch (RuntimeException | LinkageError ex) {
                logger.log(Level.SEVERE, "An exam command failed: " + line, ex);
            }
        }
    }

    /** A command line ready for the console: its {@link #values}, and no leading slash. */
    public static @NotNull String fill(@NotNull String command, @NotNull String playerName, @NotNull UUID player,
                                       @NotNull UnaryOperator<String> placeholders) {
        String filled = values(command, playerName, player, placeholders).trim();
        return filled.startsWith("/") ? filled.substring(1) : filled;
    }

    /**
     * Fills PlaceholderAPI's placeholders first, then {@code %player_name%} and {@code %player_uuid%}
     * for servers without PlaceholderAPI or its player expansion, which 1.x left unfilled.
     */
    static @NotNull String values(@NotNull String text, @NotNull String playerName, @NotNull UUID player,
                                  @NotNull UnaryOperator<String> placeholders) {
        return placeholders.apply(text)
                .replace("%player_name%", playerName)
                .replace("%player_uuid%", player.toString());
    }
}
