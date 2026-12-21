package com.minecraftcitiesnetwork.exams.paper.config;

import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinitionParser;
import com.minecraftcitiesnetwork.exams.core.exam.ParsedExam;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reads every {@code exams/*.yml}. One broken file or exam is skipped with a warning; the rest load.
 * Blocks, so not for the main thread while the server runs.
 */
public final class ExamFiles {

    private static final String FOLDER = "exams";
    private static final String EXAMPLE = "example.yml";

    private final Path folder;
    private final Function<String, @Nullable InputStream> bundled;
    private final Predicate<String> knownStatistic;
    private final Consumer<String> warn;

    /**
     * @param folder         the plugin's data folder
     * @param bundled        opens a file in the jar, or gives null when it has none of that name
     * @param knownStatistic whether a statistic name is one the server has and Exams can read
     */
    public ExamFiles(@NotNull Path folder, @NotNull Function<String, @Nullable InputStream> bundled,
                     @NotNull Predicate<String> knownStatistic, @NotNull Consumer<String> warn) {
        this.folder = folder;
        this.bundled = bundled;
        this.knownStatistic = knownStatistic;
        this.warn = warn;
    }

    /** @return the usable exams by id, in file name order */
    public @NotNull Map<String, ExamDefinition> load() throws IOException {
        Path exams = this.folder.resolve(FOLDER);
        if (Files.notExists(exams)) {
            copyExample(exams);
        }
        List<Path> files;
        try (Stream<Path> listing = Files.list(exams)) {
            files = listing.filter(file -> file.getFileName().toString().endsWith(".yml")).sorted().toList();
        }
        Map<String, ExamDefinition> loaded = new LinkedHashMap<>();
        for (Path file : files) {
            String name = file.getFileName().toString();
            List<ParsedExam> parsed;
            try {
                parsed = ExamDefinitionParser.parseAll(ConfigFiles.parse(file), this.knownStatistic);
            } catch (IOException ex) {
                this.warn.accept("Skipped " + FOLDER + "/" + name + ": " + ex.getMessage());
                continue;
            }
            for (ParsedExam exam : parsed) {
                switch (exam) {
                    case ParsedExam.Invalid invalid -> this.warn.accept("Skipped exam '" + invalid.id() + "' in " + FOLDER + "/"
                            + name + ": " + invalid.reason());
                    case ParsedExam.Valid valid -> {
                        if (loaded.containsKey(valid.id())) {
                            this.warn.accept("Skipped exam '" + valid.id() + "' in " + FOLDER + "/" + name
                                    + ": another file already defines it");
                        } else {
                            loaded.put(valid.id(), valid.exam());
                            warnOfInvalidRequirements(valid.exam(), name);
                        }
                    }
                }
            }
        }
        warnOfUnknownPrerequisites(loaded);
        return loaded;
    }

    /** An invalid requirement always fails, so the exam cannot be started until it is fixed. */
    private void warnOfInvalidRequirements(@NotNull ExamDefinition exam, @NotNull String file) {
        for (Requirement requirement : exam.requirements()) {
            if (requirement instanceof Requirement.InvalidRequirement invalid) {
                this.warn.accept("Exam '" + exam.id() + "' in " + FOLDER + "/" + file + " cannot be started until "
                        + invalid.path() + " is fixed: " + invalid.reason());
            }
        }
    }

    /** Such a prerequisite is met only by a pass recorded before the exam was removed, or its permission. */
    private void warnOfUnknownPrerequisites(@NotNull Map<String, ExamDefinition> loaded) {
        for (ExamDefinition exam : loaded.values()) {
            for (String prerequisite : exam.prerequisites()) {
                if (!loaded.containsKey(prerequisite)) {
                    this.warn.accept("Exam '" + exam.id() + "' requires a pass of '" + prerequisite
                            + "', which no loaded exam has as its id");
                }
            }
        }
    }

    private void copyExample(@NotNull Path exams) throws IOException {
        Files.createDirectories(exams);
        Files.write(exams.resolve(EXAMPLE), ConfigFiles.bundledBytes(this.bundled, FOLDER + "/" + EXAMPLE));
    }
}
