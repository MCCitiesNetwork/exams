package codes.bronze.mc.exams;

import codes.bronze.mc.exams.configuration.GlobalSettings;
import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.ExamData;
import codes.bronze.mc.exams.data.SignData;
import codes.bronze.mc.exams.hook.event.ExamSignCreateEvent;
import codes.bronze.mc.exams.util.BlockPosition;
import codes.bronze.mc.exams.util.Colors;
import codes.bronze.mc.exams.yaml.YamlReaderExamData;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Inject;
import io.papermc.lib.PaperLib;
import io.papermc.lib.features.blockstatesnapshot.BlockStateSnapshotResult;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.configuration.ConfigurationSection;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.stream.Collectors;

public class SimpleExamRegistry implements IExamRegistry {

    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .enableComplexMapKeySerialization()
            .disableHtmlEscaping()
            .create();

    private static final String MARKER = "[Exam]";

    @Inject
    private GlobalSettings globalSettings;
    @Inject
    private ExamsPlugin plugin;

    private final Map<String, ExamData> exams = new HashMap<>();
    private final Map<BlockPosition, String> signs = new HashMap<>();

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
        return new HashSet<>(this.exams.keySet());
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

        if (!Colors.strip(globalSettings.signsHeader(MARKER)).equals(Colors.strip(sign.getLine(0).trim()))) {
            return Optional.empty();
        }

        return Optional.ofNullable(exams.get(signs.get(BlockPosition.from(block))));
    }

    @Override
    public @NotNull Optional<Exam> retrieveExam(@NotNull final Player player) {
        return Optional.empty();
    }

    @Override
    public @NotNull Optional<String> removeExamSign(@NotNull final BlockPosition blockPosition) {
        Optional<ExamData> optionalExamData = findExamBySign(blockPosition.getBlock());
        optionalExamData.ifPresent((unused) -> blockPosition.getBlock().setType(Material.AIR));
        if (optionalExamData.isPresent()) {
            return Optional.empty();
        } else {
            return Optional.of("No exam sign found!");
        }
    }

    @Override
    public @NotNull Optional<String> removeExamSign(@Nullable final Block block) {
        if (block == null) {
            return Optional.of("Not a sign!");
        }
        return removeExamSign(BlockPosition.from(block));
    }

    @Override
    public @NotNull Optional<String> createExamSign(
            @NotNull final Block block,
            @NotNull final ExamData exam,
            @NotNull final Player player
    ) {
        if (block == null || !Tag.SIGNS.isTagged(block.getType())) {
            return Optional.of("not a sign block");
        }

        if (signs.putIfAbsent(BlockPosition.from(block), exam.getName()) != null) {
            return Optional.of("already an exam sign");
        }


        final ExamSignCreateEvent createEvent = new ExamSignCreateEvent(block, player);
        plugin.getServer().getPluginManager().callEvent(createEvent);

        if (createEvent.isCancelled()) {
            return Optional.of("creation blocked");
        }


        final Sign sign = (Sign) block.getState();

        sign.setLine(0, Colors.color(plugin.getGlobalSettings().signsHeader(MARKER)));

        sign.setLine(2, exam.getMetadata().getName());

        if (exam.getMetadata().getCost() > 0.0) {
            sign.setLine(3, "$" + exam.getMetadata().getCost());
        }

        sign.update(true);
        saveSigns();
        return Optional.empty();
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
                final BlockPosition sign = data.sign;
                final String exam = data.exam;

                signs.put(sign, exam);
            }
        } catch (final FileNotFoundException ignored) {

        } catch (final JsonParseException | IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to load sign data", ex);
        }
    }

    private void saveSigns() {
        final File file = new File(plugin.getDataFolder(), "signs.json");

        try (final FileWriter writer = new FileWriter(file)) {
            GSON.toJson(signs.entrySet().stream().map(SignData::new).collect(Collectors.toList()), writer);
        } catch (final IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to save sign data", ex);
        }
    }

    @Override
    public void clear() {
        exams.clear();
        signs.clear();
    }

}
