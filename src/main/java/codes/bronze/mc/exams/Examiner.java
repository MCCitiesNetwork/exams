package codes.bronze.mc.exams;

import codes.bronze.mc.exams.base.State;
import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.ExamData;
import codes.bronze.mc.exams.data.SignData;
import codes.bronze.mc.exams.hook.Replacer;
import codes.bronze.mc.exams.hook.event.ExamCommenceEvent;
import codes.bronze.mc.exams.hook.event.ExamConcludeEvent;
import codes.bronze.mc.exams.hook.event.ExamSignCreateEvent;
import codes.bronze.mc.exams.hook.event.ExamSignRemoveEvent;
import codes.bronze.mc.exams.lang.MessageKeys;
import codes.bronze.mc.exams.util.Colors;
import codes.bronze.mc.exams.util.Format;
import codes.bronze.mc.exams.yaml.YamlReaderExamData;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.configuration.ConfigurationSection;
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
import org.jetbrains.annotations.UnmodifiableView;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Collectors;

public final class Examiner implements State, Listener {

    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .enableComplexMapKeySerialization()
            .disableHtmlEscaping()
            .create();
    private static final String MARKER = "[Exam]";


    private final Map<String, ExamData> exams = new HashMap<>();
    private final Map<String, String> signs = new HashMap<>();


    private final Map<UUID, Exam> takingExams = new HashMap<>();


    @NotNull
    private final codes.bronze.mc.exams.ExamsPlugin plugin;


    Examiner(@NotNull final codes.bronze.mc.exams.ExamsPlugin plugin) {
        this.plugin = plugin;
    }


    @Override
    public void load() {
        loadExams();
        loadSigns();

        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void kill() {
        saveSigns();

        exams.clear();
        signs.clear();

        HandlerList.unregisterAll(this);
    }


    @NotNull
    @UnmodifiableView
    public Collection<String> getExamNames() {
        return Collections.unmodifiableSet(this.exams.keySet());
    }


    @NotNull
    public Optional<ExamData> findExamByName(@NotNull final String name) {
        return Optional.ofNullable(this.exams.get(name));
    }

    @NotNull
    public Optional<ExamData> findExamBySign(@Nullable final Block block) {
        if (block == null || !Tag.SIGNS.isTagged(block.getType())) {
            return Optional.empty();
        }

        //noinspection ConstantConditions {bad spigot annotation}
        if (!Colors.strip(plugin.getConfig().getString("plugin.signs-header", MARKER))
                .equals(Colors.strip(((Sign) block.getState()).getLine(0)).trim())) {
            return Optional.empty();
        }

        return Optional.ofNullable(exams.get(signs.get(Format.encoded(block.getLocation()))));
    }


    @NotNull
    public Optional<Exam> retrieveExam(@NotNull final Player player) {
        return Optional.ofNullable(takingExams.get(player.getUniqueId()));
    }


    @NotNull
    public Optional<Exam> commenceExam(@NotNull final Player player, @NotNull final ExamData data) {
        final Exam prev = takingExams.get(player.getUniqueId());
        if (prev != null) {
            return Optional.empty();
        }

        final Exam exam = new Exam(data, plugin, player);

        final ExamCommenceEvent event = new ExamCommenceEvent(exam, player);
        plugin.getServer().getPluginManager().callEvent(event);

        if (event.isCancelled()) {
            return Optional.empty();
        }

        takingExams.put(player.getUniqueId(), exam);

        return Optional.of(exam);
    }

    @NotNull
    public Optional<Exam> concludeExam(@NotNull final Player player) {
        final Exam exam = takingExams.remove(player.getUniqueId());
        if (exam == null) {
            return Optional.empty();
        }
        
        plugin.getServer().getPluginManager().callEvent(new ExamConcludeEvent(exam, player));

        return Optional.of(exam);
    }


    /**
     * @return empty optional if created successfully, otherwise contains a message as to why it wasn't
     */
    public Optional<String> createExamSign(final Block block, final ExamData exam, final Player player) {
        if (block == null || !Tag.SIGNS.isTagged(block.getType())) {
            return Optional.of("not a sign block");
        }

        if (signs.putIfAbsent(Format.encoded(block.getLocation()), exam.getName()) != null) {
            return Optional.of("already an exam sign");
        }


        final ExamSignCreateEvent createEvent = new ExamSignCreateEvent(block, player);
        plugin.getServer().getPluginManager().callEvent(createEvent);

        if (createEvent.isCancelled()) {
            return Optional.of("creation blocked");
        }


        final Sign sign = (Sign) block.getState();

        //noinspection ConstantConditions {bad spigot annotation}
        sign.setLine(0, Colors.color(plugin.getConfig().getString("plugin.signs-header", MARKER)));

        sign.setLine(2, exam.getMetadata().getName());

        if (exam.getMetadata().getCost() > 0.0) {
            sign.setLine(3, "$" + exam.getMetadata().getCost());
        }

        sign.update(true);

        saveSigns();

        return Optional.empty();
    }

    public Optional<String> deleteExamSign(final Block block) {
        if (block == null || !Tag.SIGNS.isTagged(block.getType())) {
            return Optional.of("not a sign block");
        }

        if (signs.remove(Format.encoded(block.getLocation())) == null) {
            return Optional.of("not an exam sign");
        }

        block.setType(Material.AIR);

        saveSigns();

        return Optional.empty();
    }


    public void awardPassCommands(final Exam exam) {
        final ExamData examData = exam.getData();
        final List<String> passCommands = examData.getPassCmds();
        final Replacer replacer = plugin.getReplacer();
        final Player player = exam.getPlayer();
        for (String command : passCommands) {
            // Fill placeholders
            final String newCommand = replacer.set(player, command);
            Bukkit.getServer().dispatchCommand(Bukkit.getConsoleSender(), newCommand);
        }
    }


    private void loadExams() {
        final ConfigurationSection section = plugin.getConfig().getConfigurationSection("exams");
        if (section == null) {
            return;
        }

        for (final String name : section.getKeys(false)) {
            try {
                final Optional<ExamData> exam = YamlReaderExamData.INSTANCE.read(section.getConfigurationSection(name));
                if (!exam.isPresent()) {
                    continue;
                }

                exams.put(name, exam.get());
            } catch (final IllegalStateException ex) {
                plugin.getLogger().log(Level.WARNING, "failed to read exam: " + name, ex);
            }
        }
    }

    private void loadSigns() {
        try (final FileReader reader = new FileReader(new File(plugin.getDataFolder(), "signs.json"))) {
            final List<SignData> saved = GSON.fromJson(
                    reader,
                    TypeToken.getParameterized(ArrayList.class, SignData.class).getType()
            );
            if (saved == null || saved.isEmpty()) {
                return;
            }

            for (final SignData data : saved) {
                final String sign = data.sign;
                final String exam = data.exam;

                signs.put(sign, exam);
            }
        } catch (final FileNotFoundException ignored) {

        } catch (final JsonParseException | IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to load sign datas", ex);
        }
    }

    private void saveSigns() {
        final File file = new File(plugin.getDataFolder(), "signs.json");

        try (final FileWriter writer = new FileWriter(file)) {
            GSON.toJson(signs.entrySet().stream().map(SignData::new).collect(Collectors.toList()), writer);
        } catch (final IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to save sign datas", ex);
        }
    }


    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExamSignBreak(@NotNull final BlockBreakEvent event) {
        if (!findExamBySign(event.getBlock()).isPresent()) {
            return;
        }

        if (!event.getPlayer().hasPermission("exams.command.create")) {

            event.setCancelled(true); // no permission to break exam signs

            return;
        }

        final ExamSignRemoveEvent removeEvent = new ExamSignRemoveEvent(event.getBlock(), event.getPlayer());
        plugin.getServer().getPluginManager().callEvent(removeEvent);

        if (removeEvent.isCancelled()) {

            event.setCancelled(true); // remove event cancelled

            return;
        }

        event.setCancelled(!deleteExamSign(event.getBlock()).isPresent()); // cancel if the sign could not be deleted
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExamSignClick(@NotNull final PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        final Optional<ExamData> data = findExamBySign(event.getClickedBlock());
        if (!data.isPresent()) {
            return;
        }

        event.setCancelled(true);

        if (takingExams.containsKey(event.getPlayer().getUniqueId())) {

            plugin.sendMessage(event.getPlayer(), MessageKeys.ERROR__SIGN__ALREADY_TAKING_EXAM);

            return;
        }

        if (!data.get().getMetadata().getNeeds().stream().allMatch(exam -> event
                .getPlayer()
                .hasPermission("exams.exam." + exam))) {

            final String required =
                    data.get().getMetadata().getNeeds().stream().map(exams::get).filter(Objects::nonNull).map(exam -> exam
                            .getMetadata()
                            .getName())
                            .collect(Collectors.joining(", "));


            plugin.sendMessage(event.getPlayer(), MessageKeys.ERROR__SIGN__MISSING_NEEDED_EXAMS, "{required}", required);

            return;
        }

        if (data.get().getMetadata().getCost() > 0.0 && !plugin.getExchange().charge(
                event.getPlayer(),
                data.get().getMetadata().getCost()
        )) {

            plugin.sendMessage(event.getPlayer(), MessageKeys.ERROR__SIGN__NOT_ENOUGH_MONEY, "{required}",
                    NumberFormat.getCurrencyInstance().format(data.get().getMetadata().getCost())
            );

            return;
        }


        final Optional<Exam> exam = commenceExam(event.getPlayer(), data.get());
        if (!exam.isPresent()) {
            return;
        }

        if (!exam.get().promptQuestion()) {
            // failure to prompt... oopsies
            concludeExam(event.getPlayer());
        }
    }


    @EventHandler
    public void onQuit(@NotNull final PlayerQuitEvent event) {
        concludeExam(event.getPlayer()); // maybe log to console?
    }


}
