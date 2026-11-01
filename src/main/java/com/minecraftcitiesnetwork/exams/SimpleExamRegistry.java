package com.minecraftcitiesnetwork.exams;

import com.minecraftcitiesnetwork.exams.data.ExamData;
import com.minecraftcitiesnetwork.exams.data.TriggerData;
import com.minecraftcitiesnetwork.exams.hook.event.ExamTriggerCreateEvent;
import com.minecraftcitiesnetwork.exams.util.BlockPosition;
import com.minecraftcitiesnetwork.exams.yaml.YamlReaderExamData;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Inject;
import org.bukkit.Material;
import org.bukkit.block.Block;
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

    private final Map<String, ExamData> exams = new HashMap<>();
    private final Map<BlockPosition, String> triggers = new HashMap<>();

    @Inject
    private ExamsPlugin plugin;

    @Override
    public void load() {
        loadExams();
        loadTriggers();
    }

    @Override
    public void kill() {
        saveTriggers();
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
    public @NotNull Optional<ExamData> findExamByBlock(@Nullable final Block block) {
        if (block == null) {
            return Optional.empty();
        }
        final String examName = triggers.get(BlockPosition.from(block));
        if (examName == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(exams.get(examName));
    }

    @Override
    public @NotNull Optional<String> removeExamTrigger(@Nullable final Block block) {
        if (block == null) {
            return Optional.of("No exam block found!");
        }
        return removeExamTrigger(BlockPosition.from(block));
    }

    @Override
    public @NotNull Optional<String> removeExamTrigger(@NotNull final BlockPosition blockPosition) {
        Optional<ExamData> optionalExamData = findExamByBlock(blockPosition.getBlock());
        optionalExamData.ifPresent(unused -> {
            blockPosition.getBlock().setType(Material.AIR);
            triggers.remove(blockPosition);
        });
        if (optionalExamData.isPresent()) {
            return Optional.empty();
        } else {
            return Optional.of("No exam trigger found!");
        }
    }

    @Override
    public @NotNull Optional<String> createExamTrigger(
            @NotNull final Block block,
            @NotNull final ExamData exam,
            @NotNull final Player player
    ) {
        if (triggers.putIfAbsent(BlockPosition.from(block), exam.name()) != null) {
            return Optional.of("already an exam trigger");
        }


        final ExamTriggerCreateEvent createEvent = new ExamTriggerCreateEvent(block, player);
        plugin.getServer().getPluginManager().callEvent(createEvent);

        if (createEvent.isCancelled()) {
            return Optional.of("creation blocked");
        }


        saveTriggers();
        return Optional.empty();
    }

    @Override
    public void clear() {
        exams.clear();
        triggers.clear();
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

    private void loadTriggers() {
        final File triggersFile = new File(plugin.getDataFolder(), "triggers.json");
        final File legacyFile = new File(plugin.getDataFolder(), "signs.json");
        final File fileToRead = triggersFile.exists() ? triggersFile : legacyFile;

        try (final FileReader reader = new FileReader(fileToRead)) {
            final List<TriggerData> saved = GSON.fromJson(
                    reader,
                    TypeToken.getParameterized(ArrayList.class, TriggerData.class).getType()
            );
            if (saved == null || saved.isEmpty()) {
                return;
            }

            for (final TriggerData data : saved) {
                final BlockPosition sign = data.position;
                final String examName = data.examName;

                triggers.put(sign, examName);
            }
        } catch (final FileNotFoundException ignored) {
            // No data to load
        } catch (final JsonParseException | IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to load trigger data", ex);
        }
    }

    private void saveTriggers() {
        final File file = new File(plugin.getDataFolder(), "triggers.json");
        final Map<BlockPosition, String> savesigns = new HashMap<>(triggers);

        try (final FileWriter writer = new FileWriter(file)) {
            GSON.toJson(savesigns.entrySet().stream().map(e -> new TriggerData(e.getKey(), e.getValue())).toList(), writer);
        } catch (final IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to save trigger data", ex);
        }
    }

}
