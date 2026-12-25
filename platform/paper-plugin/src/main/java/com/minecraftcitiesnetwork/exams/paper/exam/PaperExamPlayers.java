package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import com.minecraftcitiesnetwork.exams.paper.i18n.Chat;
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
            Chat.send(online, message);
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
        return this.requirements.failures(requirements, new PaperPlayerFacts(online, this.placeholders, this.logger));
    }

    @Override
    public void show(@NotNull UUID player, @NotNull Attempt attempt, @NotNull Instant now, @NotNull AnswerHandler answers) {
        Player online = this.server.getPlayer(player);
        if (online != null) {
            this.screens.show(online, attempt, now, answers, placeholder -> shownValue(online, placeholder));
        }
    }

    @Override
    public void closeScreen(@NotNull UUID player) {
        Player online = this.server.getPlayer(player);
        if (online != null) {
            this.screens.close(online);
        }
    }

    @Override
    public void runCommands(@NotNull UUID player, @NotNull List<String> commands) {
        OfflinePlayer target = this.server.getOfflinePlayer(player);
        String name = Objects.requireNonNullElse(target.getName(), player.toString());
        CommandText.runAll(commands, command -> CommandText.fill(command, name, player, text -> placeholders(target, text)),
                line -> this.server.dispatchCommand(this.server.getConsoleSender(), line), this.logger);
    }

    private @NotNull String placeholders(@NotNull OfflinePlayer player, @NotNull String text) {
        return this.placeholders == null ? text : this.placeholders.apply(player, text);
    }

    /** One placeholder in an exam's text. One that fails shows as written: the question must still open. */
    private @NotNull String shownValue(@NotNull Player player, @NotNull String placeholder) {
        try {
            return CommandText.values(placeholder, player.getName(), player.getUniqueId(), text -> placeholders(player, text));
        } catch (RuntimeException | LinkageError ex) {
            this.logger.log(Level.WARNING, "Could not fill " + placeholder + " in an exam for " + player.getName(), ex);
            return placeholder;
        }
    }
}
