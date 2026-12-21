package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import com.minecraftcitiesnetwork.exams.paper.screen.AnswerHandler;
import com.minecraftcitiesnetwork.exams.paper.screen.QuestionScreens;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@link ExamPlayers} on a live server. Verified by hand: it is a thin layer over Bukkit. */
public final class PaperExamPlayers implements ExamPlayers {

    private final Server server;
    private final QuestionScreens screens;
    private final RequirementEvaluator requirements;
    private final @Nullable BiFunction<OfflinePlayer, String, String> placeholders;
    private final Logger logger;

    /** @param placeholders PlaceholderAPI's filler, or null when it is not installed */
    public PaperExamPlayers(@NotNull Server server, @NotNull QuestionScreens screens, @NotNull RequirementEvaluator requirements,
                            @Nullable BiFunction<OfflinePlayer, String, String> placeholders, @NotNull Logger logger) {
        this.server = server;
        this.screens = screens;
        this.requirements = requirements;
        this.placeholders = placeholders;
        this.logger = logger;
    }

    @Override
    public boolean online(@NotNull UUID player) {
        return this.server.getPlayer(player) != null;
    }

    @Override
    public void send(@NotNull UUID player, @NotNull Component message) {
        Player online = this.server.getPlayer(player);
        if (online != null) {
            online.sendMessage(message);
        }
    }

    @Override
    public boolean hasPermission(@NotNull UUID player, @NotNull String node) {
        Player online = this.server.getPlayer(player);
        return online != null && online.hasPermission(node);
    }

    @Override
    public @NotNull List<Component> requirementFailures(@NotNull UUID player, @NotNull List<Requirement> requirements) {
        Player online = this.server.getPlayer(player);
        if (online == null) {
            return List.of();
        }
        return this.requirements.failures(requirements, new PaperPlayerFacts(online, this.placeholders));
    }

    @Override
    public void show(@NotNull UUID player, @NotNull Attempt attempt, @NotNull Instant now, @NotNull AnswerHandler answers) {
        Player online = this.server.getPlayer(player);
        if (online != null) {
            this.screens.show(online, attempt, now, answers);
        }
    }

    @Override
    public void closeScreen(@NotNull UUID player) {
        Player online = this.server.getPlayer(player);
        if (online != null) {
            online.closeDialog();
        }
    }

    @Override
    public void runCommands(@NotNull UUID player, @NotNull List<String> commands) {
        OfflinePlayer target = this.server.getOfflinePlayer(player);
        String name = Objects.requireNonNullElse(target.getName(), player.toString());
        for (String command : commands) {
            String filled = CommandText.fill(command, name, player,
                    text -> this.placeholders == null ? text : this.placeholders.apply(target, text));
            try {
                if (!this.server.dispatchCommand(this.server.getConsoleSender(), filled)) {
                    this.logger.warning("No command answered an exam command: " + filled);
                }
            } catch (RuntimeException ex) {
                // One broken command must not stop the rest, which may grant what the player earned.
                this.logger.log(Level.SEVERE, "An exam command failed: " + filled, ex);
            }
        }
    }
}
