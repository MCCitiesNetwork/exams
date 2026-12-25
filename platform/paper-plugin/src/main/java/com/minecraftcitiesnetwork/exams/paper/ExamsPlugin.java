package com.minecraftcitiesnetwork.exams.paper;

import com.minecraftcitiesnetwork.exams.core.exam.AttemptFactory;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.paper.command.ExamsCommand;
import com.minecraftcitiesnetwork.exams.paper.command.ReloadResult;
import com.minecraftcitiesnetwork.exams.paper.config.ConfigFiles;
import com.minecraftcitiesnetwork.exams.paper.config.ExamFiles;
import com.minecraftcitiesnetwork.exams.paper.config.ExamsSettings;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyCalls;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyProvider;
import com.minecraftcitiesnetwork.exams.paper.economy.TreasuryProviderFactory;
import com.minecraftcitiesnetwork.exams.paper.economy.VaultEconomyProvider;
import com.minecraftcitiesnetwork.exams.paper.exam.BukkitDelays;
import com.minecraftcitiesnetwork.exams.paper.exam.BukkitExamEvents;
import com.minecraftcitiesnetwork.exams.paper.exam.ExamListener;
import com.minecraftcitiesnetwork.exams.paper.exam.ExamService;
import com.minecraftcitiesnetwork.exams.paper.exam.PaperExamPlayers;
import com.minecraftcitiesnetwork.exams.paper.exam.PaperPlayerFacts;
import com.minecraftcitiesnetwork.exams.paper.exam.PlaceholderApiText;
import com.minecraftcitiesnetwork.exams.paper.exam.RequirementEvaluator;
import com.minecraftcitiesnetwork.exams.paper.exam.SqlSavedAttempts;
import com.minecraftcitiesnetwork.exams.paper.exam.WallClockDelays;
import com.minecraftcitiesnetwork.exams.paper.history.ExamPlaceholders;
import com.minecraftcitiesnetwork.exams.paper.history.ExamsExpansion;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.history.SqlAttemptStore;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageLoading;
import com.minecraftcitiesnetwork.exams.paper.reward.LuckPermsRewardGranter;
import com.minecraftcitiesnetwork.exams.paper.reward.NoRewardGranter;
import com.minecraftcitiesnetwork.exams.paper.reward.RewardGranter;
import com.minecraftcitiesnetwork.exams.paper.screen.BedrockForms;
import com.minecraftcitiesnetwork.exams.paper.screen.DialogClickListener;
import com.minecraftcitiesnetwork.exams.paper.screen.FloodgateForms;
import com.minecraftcitiesnetwork.exams.paper.screen.NoBedrockForms;
import com.minecraftcitiesnetwork.exams.paper.screen.QuestionScreens;
import com.minecraftcitiesnetwork.exams.paper.block.SqlExamBlockStore;
import com.minecraftcitiesnetwork.exams.paper.block.BukkitExamBlockEvents;
import com.minecraftcitiesnetwork.exams.paper.block.ExamBlockService;
import com.minecraftcitiesnetwork.exams.paper.block.LegacyBlocksImport;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.random.RandomGenerator;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Wires Exams together. Optional plugins are reached only through factories that return Exams'
 * own interfaces, so a server without one never loads its classes. Verified by hand on a live
 * server.
 */
public final class ExamsPlugin extends JavaPlugin {

    private static final long IO_SHUTDOWN_SECONDS = 10;
    private static final long RETRY_SECONDS = 30;
    private static final Duration UNFINISHED_WORK_LIMIT = Duration.ofSeconds(10);

    /** What the three kinds of file hold. */
    private record Files(@NotNull ConfigFiles.Loaded config, @NotNull Map<String, ExamDefinition> exams) {
    }

    /** What a reload swaps in, once the economy has looked its accounts up again. */
    private record Reload(@NotNull Files files, @NotNull EconomyProvider economy) {
    }

    /** Set in onEnable, and by each reload. Main thread only, as {@link #economy} is. */
    private @Nullable ExamsSettings settings;
    /** Read from any thread: PlaceholderAPI may ask from async chat. */
    private final AtomicReference<Map<String, ExamDefinition>> exams = new AtomicReference<>(Map.of());
    private @Nullable EconomyProvider economy;
    private final MessageContainer messages = new MessageContainer();
    /** One thread: SQLite takes one writer, and HistoryService relies on its tasks running in order. */
    private @Nullable ExecutorService io;
    /** Treasury's calls, on a thread of their own: one that hangs must not hold up the database. One thread, as it keeps accounts. */
    private @Nullable ExecutorService payments;
    private @Nullable ExamsDatabase database;
    private @Nullable ExamService examService;
    private @Nullable UnfinishedWork unfinished;
    private @Nullable SqlSavedAttempts openAttempts;
    private @Nullable HistoryService history;
    private @Nullable Runnable unregisterExpansion;
    private boolean rewardsWithoutLuckPerms;

    @Override
    public void onEnable() {
        PluginManager plugins = getServer().getPluginManager();
        Files files;
        try {
            // Here, not on another thread: nothing works without them, and the server is still starting.
            files = read();
        } catch (IOException ex) {
            disable("Could not load the config files: " + ex.getMessage(), ex);
            return;
        }
        apply(files);

        EconomyProvider economy = economy(files.config().settings());
        if (economy == null) {
            disable("Neither Treasury nor Vault with an economy plugin is installed, so exam fees cannot be taken", null);
            return;
        }
        this.economy = economy;
        getLogger().info("Exam fees go through " + economy.name());

        this.io = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("Exams IO").factory());
        // A daemon, so a call that never returns does not keep the stopped server's process alive.
        this.payments = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("Exams payments").factory());
        this.database = new ExamsDatabase(getDataFolder().toPath().resolve("exams.db"), getLogger());
        SqlExamBlockStore blockStore = new SqlExamBlockStore(this.database);
        Executor retry = CompletableFuture.delayedExecutor(RETRY_SECONDS, TimeUnit.SECONDS, this.io);
        SqlSavedAttempts openAttempts = new SqlSavedAttempts(this.database, this.io, retry, getLogger()::warning);
        this.openAttempts = openAttempts;
        List<SavedAttempt> savedAttempts;
        ExamBlockService examBlocks = new ExamBlockService(blockStore, new BukkitExamBlockEvents(getServer()), this.io,
                mainThread(), Instant::now);
        try {
            this.database.migrate();
            int imported = new LegacyBlocksImport(getDataFolder().toPath(), blockStore, Instant::now, getLogger()::warning).run();
            if (imported > 0) {
                getLogger().info("Imported " + imported + " exam blocks from 1.x");
            }
            examBlocks.load();
            savedAttempts = openAttempts.all();
        } catch (IOException ex) {
            disable("Could not import the exam blocks from 1.x: " + ex.getMessage(), ex);
            return;
        } catch (SQLException | RuntimeException ex) {
            disable("Could not open the exam database: " + ex.getMessage(), ex);
            return;
        }

        RewardGranter luckPerms = optional("LuckPerms", "", () -> LuckPermsRewardGranter.find(getServer(), getLogger()));
        this.rewardsWithoutLuckPerms = luckPerms == null;
        if (this.rewardsWithoutLuckPerms) {
            getLogger().warning("Without LuckPerms, passing an exam grants no groups or permissions, "
                    + "and passes count only from the attempt history");
        }
        RewardGranter rewards = luckPerms == null ? new NoRewardGranter() : luckPerms;
        warnAboutRewards(this.exams.get());
        BiFunction<OfflinePlayer, String, String> placeholders =
                plugins.isPluginEnabled("PlaceholderAPI") ? PlaceholderApiText::fill : null;
        HistoryService history = new HistoryService(new SqlAttemptStore(this.database), this.io, retry, mainThread(),
                getLogger()::warning);
        this.history = history;
        BedrockForms floodgate = optional("floodgate", ", so Bedrock players get the Java dialog",
                () -> FloodgateForms.create(mainThread()));
        QuestionScreens screens = new QuestionScreens(this.messages, () -> this.settings,
                floodgate == null ? new NoBedrockForms() : floodgate);
        this.unfinished = new UnfinishedWork(mainThread());
        ExamService service = new ExamService(this.exams::get, () -> this.settings, this.messages,
                new PaperExamPlayers(getServer(), screens, new RequirementEvaluator(this.messages), placeholders, getLogger()),
                new BukkitExamEvents(getServer()), new WallClockDelays(new BukkitDelays(this), Instant::now), () -> this.economy,
                new EconomyCalls(this.payments, this.unfinished), rewards, history,
                new AttemptFactory(RandomGenerator.getDefault()), openAttempts, this.unfinished, Instant::now, getLogger());
        this.examService = service;
        service.restore(savedAttempts);
        if (!savedAttempts.isEmpty()) {
            getLogger().info(savedAttempts.size() + " exam attempts open before the restart carry on when their players join");
        }

        plugins.registerEvents(new ExamListener(service, examBlocks, history, getLogger()), this);
        plugins.registerEvents(new DialogClickListener(service), this);
        // After a reload of the plugin, players already online have no record yet, and may have an attempt to carry on.
        for (Player player : getServer().getOnlinePlayers()) {
            history.load(player.getUniqueId());
            service.join(player.getUniqueId());
        }
        if (placeholders != null) {
            this.unregisterExpansion = ExamsExpansion.register(history, new ExamPlaceholders(
                    id -> Optional.ofNullable(this.exams.get().get(id)), Instant::now), getPluginMeta().getVersion());
        }
        registerCommand(new ExamsCommand.Dependencies(service, examBlocks, history, this.exams::get, () -> this.settings,
                this.messages, this::reload, getLogger()));
        getLogger().info("Loaded " + this.exams.get().size() + " exams");
    }

    @SuppressWarnings("UnstableApiUsage")
    private void registerCommand(@NotNull ExamsCommand.Dependencies dependencies) {
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(ExamsCommand.create(dependencies), ExamsCommand.DESCRIPTION, ExamsCommand.ALIASES));
    }

    @Override
    public void onDisable() {
        // First, while the IO executor still takes the saves: open attempts carry on after the restart.
        if (this.examService != null) {
            this.examService.suspendAll();
        }
        // Then payments and rewards under way, while there is still a thread to refund on.
        if (this.unfinished != null) {
            this.unfinished.finish(UNFINISHED_WORK_LIMIT).forEach(what -> getLogger().severe("Stopped before this was done, "
                    + "so check it by hand: " + what));
        }
        if (this.payments != null) {
            // Nothing is left on it but what was just logged. That must not be paid after all, with nobody
            // to finish it, nor be waited for: the database work below still has to be done.
            this.payments.shutdownNow();
        }
        if (this.openAttempts != null) {
            this.openAttempts.finish();
        }
        if (this.history != null) {
            this.history.finish();
        }
        if (this.unregisterExpansion != null) {
            this.unregisterExpansion.run();
        }
        if (this.io != null) {
            this.io.shutdown();
            try {
                if (!this.io.awaitTermination(IO_SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                    getLogger().warning("Database work was still running after " + IO_SHUTDOWN_SECONDS + " seconds");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        if (this.database != null) {
            this.database.close();
        }
    }

    /**
     * Reads every file again off the main thread, then swaps them in at once on it. When one cannot
     * be used nothing changes. Open attempts keep the exam they started with. The future never fails,
     * and completes on the main thread.
     */
    private @NotNull CompletableFuture<ReloadResult> reload() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return read();
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }, this.io).thenComposeAsync(files -> {
            // Before anything changes, as it can fail.
            EconomyProvider current = this.economy;
            return CompletableFuture.supplyAsync(
                    () -> new Reload(files, current.reloaded(files.config().settings().treasuryAccount())),
                    current.blocking() ? this.payments : Runnable::run);
        }, mainThread()).<ReloadResult>thenApplyAsync(reload -> {
            Files files = reload.files();
            apply(files);
            this.economy = reload.economy();
            warnAboutRewards(files.exams());
            return new ReloadResult.Reloaded(files.exams().size());
        }, mainThread()).exceptionallyAsync(failure -> {
            Throwable cause = failure.getCause() == null ? failure : failure.getCause();
            getLogger().log(Level.SEVERE, "Reload failed, so nothing has changed: " + cause.getMessage(), cause);
            return new ReloadResult.Failed();
        }, mainThread());
    }

    /** Any thread. Blocks. */
    private @NotNull Files read() throws IOException {
        Path folder = getDataFolder().toPath();
        ConfigFiles.Loaded config = new ConfigFiles(folder, this::getResource, getLogger()::warning).load();
        return new Files(config, new ExamFiles(folder, this::getResource, PaperPlayerFacts::readable, getLogger()::warning).load());
    }

    /** Main thread. */
    private void apply(@NotNull Files files) {
        MessageLoading.load(this.messages, files.config().messages());
        this.settings = files.config().settings();
        this.exams.set(Map.copyOf(files.exams()));
    }

    /** Treasury when installed, else Vault. Does Treasury IO: startup only. */
    private @Nullable EconomyProvider economy(@NotNull ExamsSettings settings) {
        EconomyProvider treasury = optional("Treasury", "; trying Vault",
                () -> TreasuryProviderFactory.create(getServer(), settings.treasuryAccount(), getLogger()));
        // Vault with no economy plugin behind it is not Vault failing; the caller says what is missing.
        return treasury != null ? treasury : optional("Vault", "", false, () -> VaultEconomyProvider.find(getServer(), getLogger()));
    }

    /** {@link #optional(String, String, boolean, Supplier)}, where a null means the plugin did not register its API. */
    private <T> @Nullable T optional(@NotNull String plugin, @NotNull String consequence, @NotNull Supplier<@Nullable T> factory) {
        return optional(plugin, consequence, true, factory);
    }

    /**
     * What an optional plugin's factory makes, or null, with a warning, when it is installed and
     * cannot be used. Its classes load only inside {@code factory}, so a missing plugin costs nothing.
     *
     * @param consequence what happens without it, appended to the warning
     * @param warnOnNull whether a null from {@code factory} means the plugin failed to register its API
     */
    private <T> @Nullable T optional(@NotNull String plugin, @NotNull String consequence, boolean warnOnNull,
                                     @NotNull Supplier<@Nullable T> factory) {
        if (!getServer().getPluginManager().isPluginEnabled(plugin)) {
            return null;
        }
        try {
            T made = factory.get();
            if (made == null && warnOnNull) {
                getLogger().warning(plugin + " is installed but has not registered its API" + consequence);
            }
            return made;
        } catch (LinkageError | RuntimeException ex) {
            getLogger().log(Level.WARNING, "Could not use " + plugin + consequence, ex);
            return null;
        }
    }

    private void warnAboutRewards(@NotNull Map<String, ExamDefinition> loaded) {
        if (!this.rewardsWithoutLuckPerms) {
            return;
        }
        loaded.values().stream()
                .filter(exam -> !exam.rewards().isEmpty())
                .forEach(exam -> getLogger().warning("Exam '" + exam.id() + "' has rewards, but LuckPerms is not "
                        + "installed: passing it grants none of them"));
    }

    private @NotNull Executor mainThread() {
        return getServer().getScheduler().getMainThreadExecutor(this);
    }

    private void disable(@NotNull String reason, @Nullable Throwable cause) {
        getLogger().log(Level.SEVERE, reason + ". Exams is off.", cause);
        getServer().getPluginManager().disablePlugin(this);
    }
}
