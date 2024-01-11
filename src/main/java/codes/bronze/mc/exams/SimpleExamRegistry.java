package codes.bronze.mc.exams;

import codes.bronze.mc.exams.configuration.GlobalSettings;
import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.ExamData;
import codes.bronze.mc.exams.data.SignData;
import codes.bronze.mc.exams.hook.event.ExamSignCreateEvent;
import codes.bronze.mc.exams.util.BlockPosition;
import codes.bronze.mc.exams.yaml.YamlReaderExamData;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Inject;
import io.papermc.lib.PaperLib;
import io.papermc.lib.features.blockstatesnapshot.BlockStateSnapshotResult;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;

public class SimpleExamRegistry implements IExamRegistry {

    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .enableComplexMapKeySerialization()
            .disableHtmlEscaping()
            .create();

    private static final Component MARKER = Component.text("[Exam]");
    private final Map<String, ExamData> exams = new HashMap<>();
    private final Map<BlockPosition, String> signs = new HashMap<>();

    @Inject
    private GlobalSettings globalSettings;

    @Inject
    private ExamsPlugin plugin;

    @Override
    public void load() {
        loadExams();
        loadSigns();
    }

    @Override
    public void kill() {
        saveSigns();
        clear();
    }

    @Override
    public @NotNull @UnmodifiableView Collection<String> getExamNames() {
        return Collections.unmodifiableCollection(this.exams.keySet());
    }

    @Override
    public @NotNull @UnmodifiableView Collection<ExamData> getExams() {
        return Collections.unmodifiableCollection(this.exams.values());
    }

    @Override
    public @NotNull Optional<ExamData> findExamByName(@NotNull final String name) {
        return Optional.ofNullable(exams.get(name));
    }

    @Override
    public @NotNull Optional<ExamData> findExamBySign(@Nullable final Block block) {
        if (block == null || !Tag.SIGNS.isTagged(block.getType())) {
            return Optional.empty();
        }

        final BlockStateSnapshotResult result = PaperLib.getBlockState(block, true);
        final Sign sign = (Sign) result.getState();

        for (Side side : Side.values()) {
            SignSide signSide = sign.getSide(side);
            final Component line0 = signSide.line(0);
            final String line0PlainText = PlainTextComponentSerializer.plainText().serialize(line0).trim();
            final Component signHeader = globalSettings.signsHeader(MARKER);
            final String signHeaderPlainText = PlainTextComponentSerializer.plainText().serialize(signHeader);
            if (!line0PlainText.equals(signHeaderPlainText)) {
                signs.remove(BlockPosition.from(block));
                continue;
            }
            final String examName = signs.get(BlockPosition.from(block));
            final ExamData examData = exams.get(examName);
            return Optional.ofNullable(examData);
        }
        return Optional.empty();
    }

    @Override
    public @NotNull Optional<String> removeExamSign(@Nullable final Block block) {
        if (block == null) {
            return Optional.of("Not a sign!");
        }
        return removeExamSign(BlockPosition.from(block));
    }

    @Override
    public @NotNull Optional<String> removeExamSign(@NotNull final BlockPosition blockPosition) {
        Optional<ExamData> optionalExamData = findExamBySign(blockPosition.getBlock());
        optionalExamData.ifPresent(unused -> {
            blockPosition.getBlock().setType(Material.AIR);
            signs.remove(blockPosition);
        });
        if (optionalExamData.isPresent()) {
            return Optional.empty();
        } else {
            return Optional.of("No exam sign found!");
        }
    }

    @Override
    public @NotNull Optional<String> createExamSign(
            @NotNull final Block block,
            @NotNull final ExamData exam,
            @NotNull final Player player
    ) {
        if (!Tag.SIGNS.isTagged(block.getType())) {
            return Optional.of("not a sign block");
        }

        if (signs.putIfAbsent(BlockPosition.from(block), exam.name()) != null) {
            return Optional.of("already an exam sign");
        }


        final ExamSignCreateEvent createEvent = new ExamSignCreateEvent(block, player);
        plugin.getServer().getPluginManager().callEvent(createEvent);

        if (createEvent.isCancelled()) {
            return Optional.of("creation blocked");
        }


        final Sign sign = (Sign) block.getState();
        SignSide signSide = sign.getSide(sign.getInteractableSideFor(player));
        signSide.line(0, globalSettings.signsHeader(MARKER));

        signSide.line(2, Component.text(exam.metadata().getName()));

        if (exam.metadata().getCost() > 0.0) {
            signSide.line(3, Component.text("$" + exam.metadata().getCost()));
        }

        sign.update(true);
        saveSigns();
        return Optional.empty();
    }

    @Override
    public void clear() {
        exams.clear();
        signs.clear();
    }

    private void loadExams() {
        File examsFolder = new File(plugin.getDataFolder(), "exams");
        if (!examsFolder.isDirectory()) {
            return;
        }
        File[] files = examsFolder.listFiles((dir, fileName) -> fileName.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            YamlConfiguration configuration = new YamlConfiguration();
            try {
                configuration.load(file);
            } catch (IOException | InvalidConfigurationException ex) {
                plugin.getLogger().throwing(getClass().getSimpleName(), "loadExams", ex);
                continue;
            }
            parseExams(configuration).forEach(examData -> this.exams.put(examData.name(), examData));
        }
    }

    private Collection<ExamData> parseExams(ConfigurationSection section) {
        Collection<ExamData> examDatas = new ArrayList<>();
        for (final String name : section.getKeys(false)) {
            try {
                final Optional<ExamData> exam = YamlReaderExamData.INSTANCE.read(section.getConfigurationSection(name));
                exam.ifPresent(examDatas::add);
            } catch (final IllegalStateException ex) {
                plugin.getLogger().log(Level.WARNING, () -> "failed to read exam: " + name);
                plugin.getLogger().throwing(getClass().getName(), "parseExam", ex);
            }
        }
        return examDatas;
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
                final BlockPosition sign = data.signPosition;
                final String examName = data.examName;

                signs.put(sign, examName);
            }
        } catch (final FileNotFoundException ignored) {
            // No data to load
        } catch (final JsonParseException | IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to load sign data", ex);
        }
    }

    private void saveSigns() {
        final File file = new File(plugin.getDataFolder(), "signs.json");

        try (final FileWriter writer = new FileWriter(file)) {
            GSON.toJson(signs.entrySet().stream().map(SignData::new).toList(), writer);
        } catch (final IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to save sign data", ex);
        }
    }

}
