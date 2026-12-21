package com.minecraftcitiesnetwork.exams.paper.config;

import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinitionParser;
import com.minecraftcitiesnetwork.exams.core.exam.ParsedExam;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
                parsed = ExamDefinitionParser.parseAll(ConfigFiles.parse(file));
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
                            loaded.put(valid.id(), checked(valid.exam(), name));
                        }
                    }
                }
            }
        }
        return loaded;
    }

    /** Replaces statistics the server does not know, and warns of every requirement that will always fail. */
    private @NotNull ExamDefinition checked(@NotNull ExamDefinition exam, @NotNull String file) {
        List<Requirement> requirements = new ArrayList<>();
        for (Requirement requirement : exam.requirements()) {
            Requirement checked = requirement;
            if (requirement instanceof Requirement.StatisticRequirement statistic
                    && !this.knownStatistic.test(statistic.statistic())) {
                checked = new Requirement.InvalidRequirement(exam.id() + ".meta.predicates",
                        statistic.statistic() + " is not a statistic Exams can read");
            }
            if (checked instanceof Requirement.InvalidRequirement invalid) {
                this.warn.accept("Exam '" + exam.id() + "' in " + FOLDER + "/" + file + " cannot be started until "
                        + invalid.path() + " is fixed: " + invalid.reason());
            }
            requirements.add(checked);
        }
        return new ExamDefinition(exam.id(), exam.name(), exam.cost(), exam.passPercentage(), exam.prerequisites(),
                requirements, exam.refundOnCancel(), exam.feeAccount(), exam.questionsPerAttempt(), exam.shuffleAnswers(),
                exam.retakeCooldownSeconds(), exam.timeLimitSeconds(), exam.rewards(), exam.takeCommands(),
                exam.passCommands(), exam.questions());
    }

    private void copyExample(@NotNull Path exams) throws IOException {
        Files.createDirectories(exams);
        try (InputStream in = this.bundled.apply(FOLDER + "/" + EXAMPLE)) {
            if (in == null) {
                throw new IOException("No " + FOLDER + "/" + EXAMPLE + " in the jar");
            }
            Files.write(exams.resolve(EXAMPLE), in.readAllBytes());
        }
    }
}
