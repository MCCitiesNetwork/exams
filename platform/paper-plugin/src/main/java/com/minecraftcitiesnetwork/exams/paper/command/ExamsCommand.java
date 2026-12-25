package com.minecraftcitiesnetwork.exams.paper.command;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import com.minecraftcitiesnetwork.exams.paper.config.ExamsSettings;
import com.minecraftcitiesnetwork.exams.paper.economy.Amounts;
import com.minecraftcitiesnetwork.exams.paper.exam.ExamService;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.i18n.Chat;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.screen.ExamText;
import com.minecraftcitiesnetwork.exams.paper.block.Positions;
import com.minecraftcitiesnetwork.exams.paper.block.ExamBlockService;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /exams}. Translates arguments in and messages out; the rules live in the services.
 * Verified by hand on a live server.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ExamsCommand {

    public static final String DESCRIPTION = "Take exams, and manage exam blocks";
    public static final List<String> ALIASES = List.of("exam");

    private static final String LETTER = "letter";
    private static final String EXAM = "exam";
    private static final String PLAYER = "player";
    private static final int HISTORY_ROWS = 10;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    /** What the command works with. */
    public record Dependencies(@NotNull ExamService exams, @NotNull ExamBlockService examBlocks, @NotNull HistoryService history,
                               @NotNull Supplier<Map<String, ExamDefinition>> definitions,
                               @NotNull Supplier<ExamsSettings> settings, @NotNull MessageContainer messages,
                               @NotNull Supplier<CompletableFuture<ReloadResult>> reload, @NotNull Logger logger) {
    }

    private ExamsCommand() {
    }

    public static @NotNull LiteralCommandNode<CommandSourceStack> create(@NotNull Dependencies deps) {
        return Commands.literal("exams")
                .executes(context -> reply(context, deps.messages().messageFor(MessageKeys.COMMON_USAGE)))
                .then(Commands.argument(LETTER, StringArgumentType.word())
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.ANSWER))
                        .executes(context -> answer(context, deps)))
                .then(Commands.literal("answer")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.ANSWER))
                        .then(Commands.argument(LETTER, StringArgumentType.word())
                                .executes(context -> answer(context, deps))))
                .then(Commands.literal("list")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.LIST))
                        .executes(context -> list(context, deps)))
                .then(Commands.literal("show")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.SHOW))
                        .executes(context -> asPlayer(context, deps, player -> deps.exams().show(player.getUniqueId()))))
                .then(Commands.literal("cancel")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.CANCEL))
                        .executes(context -> asPlayer(context, deps, player -> deps.exams().cancel(player.getUniqueId()))))
                .then(Commands.literal("history")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.HISTORY))
                        .executes(context -> asPlayer(context, deps,
                                player -> history(context.getSource().getSender(), player, deps)))
                        .then(Commands.argument(PLAYER, StringArgumentType.word())
                                .requires(source -> source.getSender().hasPermission(ExamsPermissions.HISTORY_OTHERS))
                                .executes(context -> historyOf(context, deps))))
                .then(Commands.literal("create")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.CREATE))
                        // Greedy, because an id is any YAML key: a word takes no apostrophe, accent or space.
                        .then(Commands.argument(EXAM, StringArgumentType.greedyString())
                                .suggests((context, builder) -> {
                                    deps.definitions().get().keySet().stream().sorted()
                                            .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase()))
                                            .forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(context -> asPlayer(context, deps,
                                        player -> create(player, StringArgumentType.getString(context, EXAM).trim(), deps)))))
                .then(Commands.literal("remove")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.REMOVE))
                        .executes(context -> asPlayer(context, deps, player -> delete(player, deps))))
                .then(Commands.literal("reload")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.RELOAD))
                        .executes(context -> reload(context, deps)))
                .build();
    }

    private static int answer(@NotNull CommandContext<CommandSourceStack> context, @NotNull Dependencies deps) {
        String letter = StringArgumentType.getString(context, LETTER);
        return asPlayer(context, deps, player -> deps.exams().answerLetter(player.getUniqueId(), letter));
    }

    private static int list(@NotNull CommandContext<CommandSourceStack> context, @NotNull Dependencies deps) {
        CommandSender sender = context.getSource().getSender();
        MessageContainer messages = deps.messages();
        List<ExamDefinition> exams = deps.definitions().get().values().stream()
                .sorted((a, b) -> a.id().compareTo(b.id()))
                .toList();
        if (exams.isEmpty()) {
            Chat.send(sender, messages.messageFor(MessageKeys.LIST_EMPTY));
            return Command.SINGLE_SUCCESS;
        }
        Chat.send(sender, messages.messageFor(MessageKeys.LIST_HEADER));
        for (ExamDefinition exam : exams) {
            Chat.send(sender, messages.messageFor(MessageKeys.LIST_ROW,
                    ExamText.name(exam), Amounts.amount(exam.cost())));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int historyOf(@NotNull CommandContext<CommandSourceStack> context, @NotNull Dependencies deps) {
        CommandSender sender = context.getSource().getSender();
        String name = StringArgumentType.getString(context, PLAYER);
        // Only players this server has seen: no lookup at Mojang from a command.
        OfflinePlayer target = sender.getServer().getOfflinePlayerIfCached(name);
        if (target == null) {
            Chat.send(sender, deps.messages().messageFor(MessageKeys.HISTORY_UNKNOWN_PLAYER, MessageContainer.value(PLAYER, name)));
            return Command.SINGLE_SUCCESS;
        }
        history(sender, target, deps);
        return Command.SINGLE_SUCCESS;
    }

    private static void history(@NotNull CommandSender sender, @NotNull OfflinePlayer target, @NotNull Dependencies deps) {
        MessageContainer messages = deps.messages();
        String name = Objects.requireNonNullElse(target.getName(), target.getUniqueId().toString());
        UUID id = target.getUniqueId();
        deps.history().recent(id, HISTORY_ROWS).whenComplete((attempts, failure) -> {
            if (failure != null) {
                deps.logger().log(Level.SEVERE, "Could not read the exam history of " + id, failure);
                Chat.send(sender, messages.messageFor(MessageKeys.COMMON_ERROR));
                return;
            }
            if (attempts.isEmpty()) {
                Chat.send(sender, messages.messageFor(MessageKeys.HISTORY_EMPTY, MessageContainer.value(PLAYER, name)));
                return;
            }
            Chat.send(sender, messages.messageFor(MessageKeys.HISTORY_HEADER, MessageContainer.value(PLAYER, name)));
            for (AttemptRecord attempt : attempts) {
                Chat.send(sender, messages.messageFor(MessageKeys.HISTORY_ROW,
                        ExamText.name(attempt.examId(), deps.definitions().get()),
                        MessageContainer.value("date", DATE.format(attempt.finished())),
                        MessageContainer.markup("outcome", messages.messageFor(outcomeKey(attempt.outcome()))),
                        MessageContainer.value("score", String.valueOf(Math.round(attempt.percent())))));
            }
        });
    }

    private static @NotNull String outcomeKey(@NotNull AttemptOutcome outcome) {
        return switch (outcome) {
            case PASSED -> MessageKeys.HISTORY_OUTCOME_PASSED;
            case FAILED -> MessageKeys.HISTORY_OUTCOME_FAILED;
            case TIMED_OUT -> MessageKeys.HISTORY_OUTCOME_TIMED_OUT;
            case CANCELLED -> MessageKeys.HISTORY_OUTCOME_CANCELLED;
            case ABANDONED -> MessageKeys.HISTORY_OUTCOME_ABANDONED;
            case EXAM_CHANGED -> MessageKeys.HISTORY_OUTCOME_EXAM_CHANGED;
        };
    }

    private static void create(@NotNull Player player, @NotNull String examId, @NotNull Dependencies deps) {
        MessageContainer messages = deps.messages();
        ExamDefinition exam = deps.definitions().get().get(examId);
        if (exam == null) {
            Chat.send(player, messages.messageFor(MessageKeys.BLOCK_UNKNOWN_EXAM, MessageContainer.value("exam", examId)));
            return;
        }
        Block block = target(player, deps);
        if (block == null) {
            return;
        }
        ExamBlockPosition position = Positions.of(block);
        switch (deps.examBlocks().create(position, player.getUniqueId(), examId)) {
            case ExamBlockService.CreateResult.AlreadyExists ignored ->
                    Chat.send(player, messages.messageFor(MessageKeys.BLOCK_ALREADY_EXISTS));
            case ExamBlockService.CreateResult.Cancelled ignored -> Chat.send(player, messages.messageFor(MessageKeys.BLOCK_BLOCKED));
            case ExamBlockService.CreateResult.Created created -> reportWrite(created.stored(), player, deps,
                    "store the exam block at " + position, messages.messageFor(MessageKeys.BLOCK_CREATED, ExamText.name(exam)));
        }
    }

    private static void delete(@NotNull Player player, @NotNull Dependencies deps) {
        MessageContainer messages = deps.messages();
        Block block = target(player, deps);
        if (block == null) {
            return;
        }
        ExamBlockPosition position = Positions.of(block);
        switch (deps.examBlocks().remove(position, player.getUniqueId())) {
            case ExamBlockService.RemoveResult.NotAnExamBlock ignored ->
                    Chat.send(player, messages.messageFor(MessageKeys.BLOCK_NOT_AN_EXAM_BLOCK));
            case ExamBlockService.RemoveResult.Cancelled ignored -> Chat.send(player, messages.messageFor(MessageKeys.BLOCK_BLOCKED));
            case ExamBlockService.RemoveResult.Removed removed -> {
                // As in 1.x, the block that started the exam goes too, before the row.
                block.setType(Material.AIR);
                reportWrite(removed.deleted(), player, deps, "delete the exam block at " + position,
                        messages.messageFor(MessageKeys.BLOCK_REMOVED));
            }
        }
    }

    /** Tells the player how a write went; a failure is logged as "Could not {@code what}". */
    private static void reportWrite(@NotNull CompletableFuture<Void> write, @NotNull Player player, @NotNull Dependencies deps,
                                    @NotNull String what, @NotNull Component success) {
        write.whenComplete((ignored, failure) -> {
            if (failure != null) {
                deps.logger().log(Level.SEVERE, "Could not " + what, failure);
                Chat.send(player, deps.messages().messageFor(MessageKeys.COMMON_ERROR));
            } else {
                Chat.send(player, success);
            }
        });
    }

    /** The block the player looks at, or null after telling them there is none in reach. */
    private static @Nullable Block target(@NotNull Player player, @NotNull Dependencies deps) {
        int distance = deps.settings().get().blockMaxDistance();
        Block block = player.getTargetBlockExact(distance);
        if (block == null || block.getType().isAir()) {
            Chat.send(player, deps.messages().messageFor(MessageKeys.BLOCK_NO_BLOCK,
                    MessageContainer.value("distance", String.valueOf(distance))));
            return null;
        }
        return block;
    }

    private static int reload(@NotNull CommandContext<CommandSourceStack> context, @NotNull Dependencies deps) {
        CommandSender sender = context.getSource().getSender();
        // The reload never fails: it logs and answers Failed itself.
        deps.reload().get().thenAccept(result -> {
            // Read now, after the swap, so a reload of messages.yml shows its own wording.
            Chat.send(sender, switch (result) {
                case ReloadResult.Reloaded reloaded -> deps.messages().messageFor(MessageKeys.RELOAD_DONE,
                        MessageContainer.value("count", String.valueOf(reloaded.exams())));
                case ReloadResult.Failed ignored -> deps.messages().messageFor(MessageKeys.RELOAD_FAILED);
            });
        });
        return Command.SINGLE_SUCCESS;
    }

    private static int asPlayer(@NotNull CommandContext<CommandSourceStack> context, @NotNull Dependencies deps,
                                @NotNull Consumer<Player> action) {
        if (context.getSource().getSender() instanceof Player player) {
            action.accept(player);
        } else {
            Chat.send(context.getSource().getSender(), deps.messages().messageFor(MessageKeys.COMMON_PLAYERS_ONLY));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int reply(@NotNull CommandContext<CommandSourceStack> context, @NotNull Component message) {
        Chat.send(context.getSource().getSender(), message);
        return Command.SINGLE_SUCCESS;
    }
}
