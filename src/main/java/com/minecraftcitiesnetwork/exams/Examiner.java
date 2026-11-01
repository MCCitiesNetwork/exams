package com.minecraftcitiesnetwork.exams;

import com.minecraftcitiesnetwork.exams.configuration.GlobalSettings;
import com.minecraftcitiesnetwork.exams.data.Exam;
import com.minecraftcitiesnetwork.exams.data.ExamData;
import com.minecraftcitiesnetwork.exams.data.ExamFactory;
import com.minecraftcitiesnetwork.exams.data.ExamMeta;
import com.minecraftcitiesnetwork.exams.data.predicate.ExamPredicate;
import com.minecraftcitiesnetwork.exams.hook.EconomyService;
import com.minecraftcitiesnetwork.exams.hook.PermissionService;
import com.minecraftcitiesnetwork.exams.hook.Replacer;
import com.minecraftcitiesnetwork.exams.hook.event.ExamCommenceEvent;
import com.minecraftcitiesnetwork.exams.hook.event.ExamConcludeEvent;
import com.minecraftcitiesnetwork.exams.hook.event.ExamTriggerRemoveEvent;
import com.minecraftcitiesnetwork.exams.lang.MessageKeys;
import com.minecraftcitiesnetwork.exams.util.MessageBridge;
import com.minecraftcitiesnetwork.exams.util.State;
import com.google.inject.Inject;
import io.papermc.paper.util.Tick;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;

public final class Examiner implements State, Listener {

    private static final NumberFormat EXAM_SCORE_FORMAT = new DecimalFormat("###.#%");
    private final Map<UUID, Exam> takingExams = new HashMap<>();

    @Inject
    private ExamFactory examFactory;

    @Inject
    private IExamRegistry examRegistry;

    @Inject
    private ExamsPlugin plugin;

    @Inject
    private MessageBridge messageBridge;

    @Inject
    private EconomyService economyService;

    @Inject
    private PermissionService permissionService;

    @Inject
    private Examiner examiner;

    @Inject
    private Replacer replacer;

    @Inject
    private GlobalSettings settings;

    @Override
    public void load() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void kill() {
        HandlerList.unregisterAll(this);
    }

    public @NotNull Optional<Exam> retrieveExam(@NotNull final Player player) {
        return Optional.ofNullable(takingExams.get(player.getUniqueId()));
    }

    public @Nullable Exam cancelExam(@NotNull final Player player) {
        return takingExams.remove(player.getUniqueId());
    }

    @NotNull
    public Optional<Exam> commenceExam(@NotNull final Player player, @NotNull final ExamData data) {
        final Exam prev = takingExams.get(player.getUniqueId());
        if (prev != null) {
            return Optional.of(prev);
        }

        final Exam exam = examFactory.createExam(data, player.getUniqueId());
        final ExamMeta meta = exam.getData().metadata();
        boolean eligible = true;
        for (ExamPredicate predicate : meta.getExamPredicates()) {
            if (!predicate.test(player)) {
                player.sendMessage(predicate.errorMessage(player));
                eligible = false;
            }
        }
        if (!eligible) {
            return Optional.empty();
        }

        if (meta.getCost() > 0.0 && !economyService.charge(player, meta.getCost())) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__TRIGGER__NOT_ENOUGH_MONEY, "{required}",
                    NumberFormat.getCurrencyInstance().format(meta.getCost())
            );
            return Optional.empty();
        }

        final ExamCommenceEvent event = new ExamCommenceEvent(exam, player);
        Bukkit.getPluginManager().callEvent(event);

        if (event.isCancelled()) {
            economyService.deposit(player, meta.getCost());
            return Optional.empty();
        }

        meta.administrator().ifPresent(admin -> economyService.deposit(admin, meta.getCost()));
        takingExams.put(player.getUniqueId(), exam);
        examiner.awardTakeCommands(exam);

        return Optional.of(exam);
    }

    @NotNull
    public Optional<Exam> concludeExam(@NotNull final Player player) {
        final Exam exam = takingExams.remove(player.getUniqueId());
        if (exam == null) {
            return Optional.empty();
        }
        final double score = exam.calculateScore();
        messageBridge.sendMessage(player, MessageKeys.MESSAGE__EXAM__SCORE, "{result}", EXAM_SCORE_FORMAT.format(score));
        Bukkit.getPluginManager().callEvent(new ExamConcludeEvent(exam, player));
        if (!exam.passing()) {

            messageBridge.sendMessage(player, MessageKeys.MESSAGE__EXAM__FAIL);
            return Optional.of(exam);
        }

        messageBridge.sendMessage(player, MessageKeys.MESSAGE__EXAM__PASS);

        examiner.awardPassCommands(exam);
        return Optional.of(exam);
    }

    public void awardPassCommands(final Exam exam) {
        final ExamData examData = exam.getData();
        final List<String> passCommands = examData.passCmds();
        final Optional<Player> optionalPlayer = exam.getPlayer();
        if (optionalPlayer.isEmpty()) {
            return;
        }
        Player player = optionalPlayer.get();
        for (String command : passCommands) {
            // Fill placeholders
            final String newCommand = replacer.set(player, command);
            Bukkit.getServer().dispatchCommand(Bukkit.getConsoleSender(), newCommand);
        }
    }

    public void awardTakeCommands(final Exam exam) {
        final ExamData examData = exam.getData();
        final List<String> takeCommands = examData.takeCmds();
        final Optional<Player> optionalPlayer = exam.getPlayer();
        if (optionalPlayer.isEmpty()) {
            return;
        }
        Player player = optionalPlayer.get();
        for (String command : takeCommands) {
            final String newCommand = replacer.set(player, command);
            Bukkit.getServer().dispatchCommand(Bukkit.getConsoleSender(), newCommand);
        }
    }


    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExamTriggerBreak(@NotNull final BlockBreakEvent event) {
        if (!examRegistry.findExamByBlock(event.getBlock()).isPresent()) {
            return;
        }

        if (!event.getPlayer().hasPermission("exams.command.create")) {

            event.setCancelled(true); // no permission to break exam trigger blocks

            return;
        }

        final ExamTriggerRemoveEvent removeEvent = new ExamTriggerRemoveEvent(event.getBlock(), event.getPlayer());
        Bukkit.getPluginManager().callEvent(removeEvent);

        if (removeEvent.isCancelled()) {

            event.setCancelled(true); // remove event cancelled

            return;
        }

        event.setCancelled(!examRegistry
                .removeExamTrigger(event.getBlock())
                .isPresent()); // cancel if the trigger position could not be deleted
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExamTriggerClick(@NotNull final PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        final Optional<ExamData> data = examRegistry.findExamByBlock(event.getClickedBlock());
        if (!data.isPresent()) {
            return;
        }

        event.setCancelled(true);

        final Player player = event.getPlayer();
        final ExamData examData = data.get();

        final Exam ongoing = takingExams.get(player.getUniqueId());
        if (ongoing != null) {
            if (ongoing.getData().name().equals(examData.name())) {
                if (!ongoing.promptQuestion()) {
                    concludeExam(player);
                }
                return;
            }
            messageBridge.sendMessage(player, MessageKeys.ERROR__TRIGGER__ALREADY_TAKING_EXAM);
            return;
        }
        final ExamMeta examMeta = examData.metadata();
        boolean hasPerms = true;
        for (String examName : examMeta.getNeeds()) {
            if (!permissionService.hasPermission(player, "exams.exam." + examName)) {
                hasPerms = false;
                break;
            }
        }
        if (!hasPerms) {
            final StringJoiner joiner = new StringJoiner(", ");
            for (String examName : examMeta.getNeeds()) {
                final Optional<ExamData> optionalExamData = examRegistry.findExamByName(examName);
                optionalExamData.map(examData1 -> examData1.metadata().getName()).ifPresent(joiner::add);
            }
            messageBridge.sendMessage(player, MessageKeys.ERROR__TRIGGER__MISSING_NEEDED_EXAMS, "{required}", joiner.toString());
            return;
        }

        final Optional<Exam> optionalExam = commenceExam(player, examData);
        optionalExam.ifPresent(exam -> {
            if (!exam.promptQuestion()) {
                // End examName if question prompt fails
                concludeExam(player);
            }
        });
    }


    @EventHandler
    public void onQuit(@NotNull final PlayerQuitEvent event) {
        if (!settings.delayExamCancellationOnDisconnect()) {
            cancelExam(event.getPlayer());
            return;
        }
        final Optional<Exam> exam = retrieveExam(event.getPlayer());
        if (exam.isEmpty()) {
            return;
        }
        UUID playerUUid = event.getPlayer().getUniqueId();
        long fiveMinutesInTicks = Tick.tick().fromDuration(Duration.ofMinutes(5));
        Bukkit.getScheduler().runTaskLater(plugin, () -> this.takingExams.remove(playerUUid), fiveMinutesInTicks);
    }


}
