package com.minecraftcitiesnetwork.exams.paper.command;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.api.event.ExamTriggerCreateEvent;
import com.minecraftcitiesnetwork.exams.api.event.ExamTriggerRemoveEvent;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.storage.TriggerPosition;
import com.minecraftcitiesnetwork.exams.paper.config.ExamsSettings;
import com.minecraftcitiesnetwork.exams.paper.economy.ExamFees;
import com.minecraftcitiesnetwork.exams.paper.exam.ExamService;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.screen.ExamText;
import com.minecraftcitiesnetwork.exams.paper.trigger.Positions;
import com.minecraftcitiesnetwork.exams.paper.trigger.TriggerService;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.pluginInfrastructure.util.CurrencyFormatter;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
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
    public record Dependencies(@NotNull ExamService exams, @NotNull TriggerService triggers, @NotNull HistoryService history,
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
                        .then(Commands.argument(EXAM, StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    deps.definitions().get().keySet().stream().sorted()
                                            .filter(id -> id.startsWith(builder.getRemainingLowerCase()))
                                            .forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(context -> asPlayer(context, deps,
                                        player -> create(player, StringArgumentType.getString(context, EXAM), deps)))))
                .then(Commands.literal("deltrigger")
                        .requires(source -> source.getSender().hasPermission(ExamsPermissions.DELTRIGGER))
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
            sender.sendMessage(messages.messageFor(MessageKeys.LIST_EMPTY));
            return Command.SINGLE_SUCCESS;
        }
        sender.sendMessage(messages.messageFor(MessageKeys.LIST_HEADER));
        for (ExamDefinition exam : exams) {
            sender.sendMessage(messages.messageFor(MessageKeys.LIST_ROW,
                    MessageContainer.markup("exam", ExamText.of(exam.name())),
                    MessageContainer.value("amount", CurrencyFormatter.format(ExamFees.payable(exam.cost())))));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int historyOf(@NotNull CommandContext<CommandSourceStack> context, @NotNull Dependencies deps) {
        CommandSender sender = context.getSource().getSender();
        String name = StringArgumentType.getString(context, PLAYER);
        // Only players this server has seen: no lookup at Mojang from a command.
        OfflinePlayer target = sender.getServer().getOfflinePlayerIfCached(name);
        if (target == null) {
            sender.sendMessage(deps.messages().messageFor(MessageKeys.HISTORY_UNKNOWN_PLAYER, MessageContainer.value(PLAYER, name)));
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
                sender.sendMessage(messages.messageFor(MessageKeys.COMMON_ERROR));
                return;
            }
            if (attempts.isEmpty()) {
                sender.sendMessage(messages.messageFor(MessageKeys.HISTORY_EMPTY, MessageContainer.value(PLAYER, name)));
                return;
            }
            sender.sendMessage(messages.messageFor(MessageKeys.HISTORY_HEADER, MessageContainer.value(PLAYER, name)));
            for (AttemptRecord attempt : attempts) {
                ExamDefinition exam = deps.definitions().get().get(attempt.examId());
                sender.sendMessage(messages.messageFor(MessageKeys.HISTORY_ROW,
                        MessageContainer.markup("exam", exam == null ? Component.text(attempt.examId()) : ExamText.of(exam.name())),
                        MessageContainer.value("date", DATE.format(attempt.finished())),
                        MessageContainer.markup("outcome", messages.messageFor(outcomeKey(attempt.outcome()))),
                        MessageContainer.value("score", String.valueOf(Math.round(attempt.score())))));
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
        };
    }

    private static void create(@NotNull Player player, @NotNull String examId, @NotNull Dependencies deps) {
        MessageContainer messages = deps.messages();
        ExamDefinition exam = deps.definitions().get().get(examId);
        if (exam == null) {
            player.sendMessage(messages.messageFor(MessageKeys.TRIGGER_UNKNOWN_EXAM, MessageContainer.value("exam", examId)));
            return;
        }
        Block block = target(player, deps);
        if (block == null) {
            return;
        }
        TriggerPosition position = Positions.of(block);
        if (deps.triggers().examAt(position).isPresent()) {
            player.sendMessage(messages.messageFor(MessageKeys.TRIGGER_ALREADY_EXISTS));
            return;
        }
        ExamTriggerCreateEvent event = new ExamTriggerCreateEvent(block, player, examId);
        player.getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            player.sendMessage(messages.messageFor(MessageKeys.TRIGGER_BLOCKED));
            return;
        }
        deps.triggers().create(position, examId).thenAccept(result -> player.sendMessage(switch (result) {
            case TriggerService.CreateResult.Created ignored -> messages.messageFor(MessageKeys.TRIGGER_CREATED,
                    MessageContainer.markup("exam", ExamText.of(exam.name())));
            case TriggerService.CreateResult.AlreadyExists ignored -> messages.messageFor(MessageKeys.TRIGGER_ALREADY_EXISTS);
            case TriggerService.CreateResult.Failed failed -> {
                deps.logger().log(Level.SEVERE, "Could not store the exam block at " + position, failed.cause());
                yield messages.messageFor(MessageKeys.COMMON_ERROR);
            }
        }));
    }

    private static void delete(@NotNull Player player, @NotNull Dependencies deps) {
        MessageContainer messages = deps.messages();
        Block block = target(player, deps);
        if (block == null) {
            return;
        }
        TriggerPosition position = Positions.of(block);
        String examId = deps.triggers().examAt(position).orElse(null);
        if (examId == null) {
            player.sendMessage(messages.messageFor(MessageKeys.TRIGGER_NOT_A_TRIGGER));
            return;
        }
        ExamTriggerRemoveEvent event = new ExamTriggerRemoveEvent(block, player, examId);
        player.getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            player.sendMessage(messages.messageFor(MessageKeys.TRIGGER_BLOCKED));
            return;
        }
        // As in 1.x, the block that started the exam goes too; the row is deleted after.
        CompletableFuture<TriggerService.RemoveResult> removing = deps.triggers().remove(position);
        block.setType(Material.AIR);
        removing.thenAccept(result -> {
            switch (result) {
                case TriggerService.RemoveResult.Removed ignored ->
                        player.sendMessage(messages.messageFor(MessageKeys.TRIGGER_REMOVED));
                case TriggerService.RemoveResult.NotATrigger ignored ->
                        player.sendMessage(messages.messageFor(MessageKeys.TRIGGER_NOT_A_TRIGGER));
                case TriggerService.RemoveResult.Failed failed -> {
                    deps.logger().log(Level.SEVERE, "Could not delete the exam block at " + position, failed.cause());
                    player.sendMessage(messages.messageFor(MessageKeys.COMMON_ERROR));
                }
            }
        });
    }

    /** The block the player looks at, or null after telling them there is none in reach. */
    private static @Nullable Block target(@NotNull Player player, @NotNull Dependencies deps) {
        int distance = deps.settings().get().triggerMaxDistance();
        Block block = player.getTargetBlockExact(distance);
        if (block == null || block.getType().isAir()) {
            player.sendMessage(deps.messages().messageFor(MessageKeys.TRIGGER_NO_BLOCK,
                    MessageContainer.value("distance", String.valueOf(distance))));
            return null;
        }
        return block;
    }

    private static int reload(@NotNull CommandContext<CommandSourceStack> context, @NotNull Dependencies deps) {
        CommandSender sender = context.getSource().getSender();
        deps.reload().get().whenComplete((result, failure) -> {
            ReloadResult outcome = failure == null ? result : new ReloadResult.Failed();
            if (failure != null) {
                deps.logger().log(Level.SEVERE, "Reload failed", failure);
            }
            // Read now, after the swap, so a reload of messages.yml shows its own wording.
            sender.sendMessage(switch (outcome) {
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
            context.getSource().getSender().sendMessage(deps.messages().messageFor(MessageKeys.COMMON_PLAYERS_ONLY));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int reply(@NotNull CommandContext<CommandSourceStack> context, @NotNull Component message) {
        context.getSource().getSender().sendMessage(message);
        return Command.SINGLE_SUCCESS;
    }
}
