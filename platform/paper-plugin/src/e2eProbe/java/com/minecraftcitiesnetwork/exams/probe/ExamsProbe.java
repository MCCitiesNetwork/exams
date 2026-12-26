package com.minecraftcitiesnetwork.exams.probe;

import com.minecraftcitiesnetwork.exams.api.event.ExamBlockCreateEvent;
import com.minecraftcitiesnetwork.exams.api.event.ExamBlockRemoveEvent;
import com.minecraftcitiesnetwork.exams.api.event.ExamCommenceEvent;
import com.minecraftcitiesnetwork.exams.api.event.ExamConcludeEvent;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The live-server tests' hands where a bot and the console have none. Every answer starts with
 * "PROBE", is sent back to whoever ran the command and logged, so a spec reads it either way.
 * Of Exams it compiles against exams-api alone, which also shows the API is enough for another plugin.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ExamsProbe extends JavaPlugin implements Listener {

    /** Which events the probe cancels: Exams' create, remove and commence, a click on a block and breaking one. "commence-kick" kicks the player instead. */
    private final Set<String> cancelling = ConcurrentHashMap.newKeySet();
    /** Counted down to release the database lock. Main thread only. */
    private CountDownLatch releaseDatabase = new CountDownLatch(0);
    /** Counted down to release Treasury's balances. Main thread only. */
    private CountDownLatch releasePayments = new CountDownLatch(0);
    private final TickTimes tickTimes = new TickTimes(getLogger());

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this.tickTimes, this);
        // Fails, with an error of Paper's, where Exams is off: its event classes are then missing.
        getServer().getPluginManager().registerEvents(this, this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar().register(
                Commands.literal("examsprobe")
                        .requires(source -> source.getSender().isOp())
                        .then(Commands.literal("cancel")
                                .then(Commands.argument("event", StringArgumentType.word())
                                        .then(Commands.argument("on", StringArgumentType.word()).executes(this::cancel))))
                        .then(Commands.literal("stat")
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .then(Commands.argument("statistic", StringArgumentType.word())
                                                .then(Commands.argument("value", IntegerArgumentType.integer(0)).executes(this::stat)))))
                        .then(Commands.literal("perm")
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .then(Commands.argument("node", StringArgumentType.greedyString()).executes(this::perm))))
                        .then(Commands.literal("world").executes(this::world))
                        .then(Commands.literal("lockdb")
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 120)).executes(this::lockDatabase)))
                        .then(Commands.literal("unlockdb").executes(this::unlockDatabase))
                        .then(Commands.literal("lockpayments")
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 40)).executes(this::lockPayments)))
                        .then(Commands.literal("unlockpayments").executes(this::unlockPayments))
                        .then(Commands.literal("plugin")
                                .then(Commands.argument("name", StringArgumentType.word()).executes(this::plugin)))
                        .then(Commands.literal("tick").executes(this::tick))
                        .then(Commands.literal("disable")
                                .then(Commands.argument("name", StringArgumentType.word()).executes(this::disable)))
                        .then(Commands.literal("balance")
                                .then(Commands.argument("holder", StringArgumentType.greedyString())
                                        .executes(this::balance)))
                        .then(Commands.literal("vaultpay")
                                .then(Commands.argument("player", StringArgumentType.word()).executes(this::vaultPay)))
                        .then(Commands.literal("seed")
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .then(Commands.argument("exam", StringArgumentType.word())
                                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 1_000_000))
                                                        .executes(this::seed)))))
                        .then(Commands.literal("target")
                                .then(Commands.argument("player", StringArgumentType.word()).executes(this::target)))
                        .then(Commands.literal("block")
                                .then(Commands.argument("x", IntegerArgumentType.integer())
                                        .then(Commands.argument("y", IntegerArgumentType.integer())
                                                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(this::block)))))
                        .build(),
                "Exams live-test probe"));
        say(null, "ready");
    }

    private int cancel(@NotNull CommandContext<CommandSourceStack> context) {
        String event = StringArgumentType.getString(context, "event").toLowerCase(Locale.ROOT);
        boolean on = StringArgumentType.getString(context, "on").equalsIgnoreCase("on");
        if (on) {
            this.cancelling.add(event);
        } else {
            this.cancelling.remove(event);
        }
        say(context, "cancel " + event + " " + (on ? "on" : "off"));
        return Command.SINGLE_SUCCESS;
    }

    private int stat(@NotNull CommandContext<CommandSourceStack> context) {
        Player player = Bukkit.getPlayerExact(StringArgumentType.getString(context, "player"));
        Statistic statistic = Statistic.valueOf(StringArgumentType.getString(context, "statistic").toUpperCase(Locale.ROOT));
        int value = IntegerArgumentType.getInteger(context, "value");
        if (player == null) {
            say(context, "stat no-such-player");
        } else {
            player.setStatistic(statistic, value);
            say(context, "stat " + player.getName() + " " + statistic + " " + player.getStatistic(statistic));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int perm(@NotNull CommandContext<CommandSourceStack> context) {
        Player player = Bukkit.getPlayerExact(StringArgumentType.getString(context, "player"));
        String node = StringArgumentType.getString(context, "node");
        say(context, "perm " + StringArgumentType.getString(context, "player") + " " + node + " "
                + (player == null ? "offline" : player.hasPermission(node)));
        return Command.SINGLE_SUCCESS;
    }

    private int world(@NotNull CommandContext<CommandSourceStack> context) {
        World world = Bukkit.getWorlds().getFirst();
        say(context, "world " + world.getUID());
        return Command.SINGLE_SUCCESS;
    }

    private int plugin(@NotNull CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "name");
        say(context, "plugin " + name + " " + state(Bukkit.getPluginManager().getPlugin(name)));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Writes attempts straight into Exams' database, in one transaction, for the stress specs.
     * {@code player} is a name, whose offline UUID is used, or {@code all} for a new random player
     * per 50 attempts. Timestamps go in through {@code setTimestamp}, as Exams' own writes do.
     */
    private int seed(@NotNull CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "player");
        String exam = StringArgumentType.getString(context, "exam");
        int count = IntegerArgumentType.getInteger(context, "count");
        UUID named = name.equals("all") ? null : Bukkit.getOfflinePlayer(name).getUniqueId();
        Thread.ofPlatform().name("ExamsProbe seed").start(() -> {
            long began = System.nanoTime();
            try (Connection connection = openDatabase();
                 PreparedStatement insert = connection.prepareStatement("INSERT INTO ExamAttempt "
                         + "(playerUuid, examId, outcome, percent, startedTime, finishedTime) VALUES (?, ?, ?, ?, ?, ?)")) {
                connection.createStatement().execute("PRAGMA busy_timeout = 30000");
                connection.setAutoCommit(false);
                long now = System.currentTimeMillis();
                UUID player = named;
                for (int i = 0; i < count; i++) {
                    if (named == null && i % 50 == 0) {
                        player = UUID.randomUUID();
                    }
                    ByteBuffer bytes = ByteBuffer.allocate(16);
                    bytes.putLong(player.getMostSignificantBits()).putLong(player.getLeastSignificantBits());
                    insert.setBytes(1, bytes.array());
                    insert.setString(2, exam);
                    // Old attempts, a day back and earlier, so no cooldown is running.
                    boolean passed = i % 3 == 0;
                    insert.setString(3, passed ? "PASSED" : "FAILED");
                    insert.setDouble(4, passed ? 100 : 50);
                    insert.setTimestamp(5, new Timestamp(now - 86_400_000L - (count - i) * 1000L - 500));
                    insert.setTimestamp(6, new Timestamp(now - 86_400_000L - (count - i) * 1000L));
                    insert.addBatch();
                    if (i % 5000 == 4999) {
                        insert.executeBatch();
                    }
                }
                insert.executeBatch();
                connection.commit();
                say(null, String.format(Locale.ROOT, "seed %s %s %d done in %d ms", name, exam, count,
                        (System.nanoTime() - began) / 1_000_000));
            } catch (Exception ex) {
                say(null, "seed failed " + ex);
            }
        });
        say(context, "seed " + name + " " + exam + " " + count);
        return Command.SINGLE_SUCCESS;
    }

    /** A block as the server has it: a bot's own copy of the world can lag or guess. */
    private int block(@NotNull CommandContext<CommandSourceStack> context) {
        int x = IntegerArgumentType.getInteger(context, "x");
        int y = IntegerArgumentType.getInteger(context, "y");
        int z = IntegerArgumentType.getInteger(context, "z");
        say(context, "block " + x + "," + y + "," + z + " " + Bukkit.getWorlds().getFirst().getBlockAt(x, y, z).getType());
        return Command.SINGLE_SUCCESS;
    }

    /** The block a player looks at, as the server has it now: what a command that takes that block would use. */
    private int target(@NotNull CommandContext<CommandSourceStack> context) {
        Player player = Bukkit.getPlayerExact(StringArgumentType.getString(context, "player"));
        Block block = player == null ? null : player.getTargetBlockExact(5);
        say(context, "target " + (block == null ? "none" : block.getX() + "," + block.getY() + "," + block.getZ()));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * A Treasury balance, logged when Treasury's database has answered: the reply to RCON is sent
     * before then. A government account is {@code gov:<name>}.
     */
    private int balance(@NotNull CommandContext<CommandSourceStack> context) {
        String holder = StringArgumentType.getString(context, "holder");
        Thread.ofPlatform().name("ExamsProbe balance").start(() -> {
            try {
                say(null, "balance " + holder + " = " + TreasuryBalances.balance(holder));
            } catch (RuntimeException | LinkageError ex) {
                say(null, "balance " + holder + " failed " + ex);
            }
        });
        say(context, "balance " + holder);
        return Command.SINGLE_SUCCESS;
    }

    /** Pays a player 1 through Vault, logged once done: the first such payment makes Treasury open an account named after this plugin. */
    private int vaultPay(@NotNull CommandContext<CommandSourceStack> context) {
        String player = StringArgumentType.getString(context, "player");
        Thread.ofPlatform().name("ExamsProbe vaultpay").start(() -> {
            try {
                say(null, "vaultpay " + player + " = " + VaultPayment.pay(player));
            } catch (RuntimeException | LinkageError ex) {
                say(null, "vaultpay " + player + " failed " + ex);
            }
        });
        say(context, "vaultpay " + player);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * The ticks since the last read, for the stress specs: their average and the slowest, so one
     * stalled tick shows even when the average hides it. TPS is the server's own, over a minute.
     */
    private int tick(@NotNull CommandContext<CommandSourceStack> context) {
        say(context, String.format(Locale.ROOT, "tick %s tps=%.2f", this.tickTimes.readAndReset(), Bukkit.getTPS()[0]));
        return Command.SINGLE_SUCCESS;
    }

    /** Disables a plugin, as a control: the stress specs measure the same load with Exams on and off. */
    private int disable(@NotNull CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "name");
        Plugin plugin = Bukkit.getPluginManager().getPlugin(name);
        if (plugin != null && plugin.isEnabled()) {
            Bukkit.getPluginManager().disablePlugin(plugin);
        }
        say(context, "disable " + name + " " + state(plugin));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Holds an exclusive lock on Exams' database, from a thread of the probe's own, until
     * {@code unlockdb} or, should a spec die before sending it, until {@code seconds} have passed.
     * SQLite then refuses Exams' reads and writes once its busy timeout runs out, which is how the
     * specs reach the paths a failing database takes.
     */
    private int lockDatabase(@NotNull CommandContext<CommandSourceStack> context) {
        int seconds = IntegerArgumentType.getInteger(context, "seconds");
        this.releaseDatabase = lock("lockdb", seconds, this::openDatabase, "BEGIN EXCLUSIVE");
        say(context, "lockdb " + seconds);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Holds every balance in Treasury's database, so a transfer waits, until {@code unlockpayments} or
     * until {@code seconds} have passed: under the 50 seconds after which the database gives a
     * waiting transfer up. Balances can still be read.
     */
    private int lockPayments(@NotNull CommandContext<CommandSourceStack> context) {
        int seconds = IntegerArgumentType.getInteger(context, "seconds");
        this.releasePayments = lock("lockpayments", seconds, this::openTreasuryDatabase, "START TRANSACTION",
                "SELECT account_id FROM account_balances_mat FOR UPDATE");
        say(context, "lockpayments " + seconds);
        return Command.SINGLE_SUCCESS;
    }

    private int unlockPayments(@NotNull CommandContext<CommandSourceStack> context) {
        this.releasePayments.countDown();
        say(context, "unlockpayments");
        return Command.SINGLE_SUCCESS;
    }

    private interface Database {
        @NotNull Connection open() throws SQLException;
    }

    /**
     * Runs {@code statements}, which take a lock, on a thread of the probe's own, and keeps it.
     *
     * @return counted down to let go before {@code seconds} have passed
     */
    private @NotNull CountDownLatch lock(@NotNull String name, int seconds, @NotNull Database database,
                                         @NotNull String... statements) {
        CountDownLatch release = new CountDownLatch(1);
        Thread.ofPlatform().name("ExamsProbe " + name).start(() -> {
            try (Connection connection = database.open();
                 Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
                say(null, name + " held");
                release.await(seconds, TimeUnit.SECONDS);
                statement.execute("ROLLBACK");
                say(null, name + " released");
            } catch (Exception ex) {
                say(null, name + " failed " + ex);
            }
        });
        return release;
    }

    /** Where Treasury's own config says its database is, through the MySQL driver Paper ships. */
    private @NotNull Connection openTreasuryDatabase() throws SQLException {
        Path file = getDataFolder().toPath().getParent().resolve("Treasury").resolve("config.yml");
        ConfigurationSection database = YamlConfiguration.loadConfiguration(file.toFile()).getConfigurationSection("database");
        if (database == null) {
            throw new SQLException("Treasury's config.yml has no database section");
        }
        return DriverManager.getConnection("jdbc:mysql://" + database.getString("host") + ":" + database.getInt("port") + "/"
                + database.getString("database"), database.getString("username"), database.getString("password"));
    }

    private int unlockDatabase(@NotNull CommandContext<CommandSourceStack> context) {
        this.releaseDatabase.countDown();
        say(context, "unlockdb");
        return Command.SINGLE_SUCCESS;
    }

    private @NotNull Connection openDatabase() throws SQLException {
        Path file = getDataFolder().toPath().getParent().resolve("Exams").resolve("exams.db");
        return DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
    }

    private static @NotNull String state(@Nullable Plugin plugin) {
        return plugin == null ? "missing" : plugin.isEnabled() ? "enabled" : "disabled";
    }

    /** Refuses a click as a plugin that protects a region does. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onClick(@NotNull PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && this.cancelling.contains("click")) {
            event.setCancelled(true);
        }
    }

    /** Refuses a break after Exams has allowed it, as another plugin may. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBreak(@NotNull BlockBreakEvent event) {
        if (this.cancelling.contains("break")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCreate(@NotNull ExamBlockCreateEvent event) {
        event.setCancelled(this.cancelling.contains("create"));
        say(null, "event create " + event.player().getName() + " " + event.examId() + " at " + where(event.block()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRemove(@NotNull ExamBlockRemoveEvent event) {
        event.setCancelled(this.cancelling.contains("remove"));
        say(null, "event remove " + event.player().getName() + " " + event.examId() + " at " + where(event.block()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommence(@NotNull ExamCommenceEvent event) {
        event.setCancelled(this.cancelling.contains("commence"));
        if (this.cancelling.contains("commence-kick")) {
            event.player().kick();
        }
        say(null, "event commence " + event.player().getName() + " " + event.attempt().examId() + " questions="
                + event.attempt().questionCount());
    }

    @EventHandler
    public void onConclude(@NotNull ExamConcludeEvent event) {
        say(null, String.format(Locale.ROOT, "event conclude %s %s %s score=%.2f passed=%s answered=%d/%d",
                event.player().getName(), event.attempt().examId(), event.outcome(), event.attempt().score(), event.passed(),
                event.attempt().questionIndex(), event.attempt().questionCount()));
    }

    private static @NotNull String where(@NotNull org.bukkit.block.Block block) {
        return block.getX() + "," + block.getY() + "," + block.getZ();
    }

    private void say(CommandContext<CommandSourceStack> context, @NotNull String line) {
        getLogger().info("PROBE " + line);
        if (context != null) {
            context.getSource().getSender().sendMessage("PROBE " + line);
        }
    }
}
