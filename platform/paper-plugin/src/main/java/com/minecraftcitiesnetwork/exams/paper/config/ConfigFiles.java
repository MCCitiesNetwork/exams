package com.minecraftcitiesnetwork.exams.paper.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.NodeStyle;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

/**
 * Reads config.yml and messages.yml. A file is only written when the operator has none: after that
 * it is theirs, and what a new version adds is in {@code defaults/}. Blocks, so not for the main
 * thread while the server runs.
 */
public final class ConfigFiles {

    /** Both files, read and mapped. {@code messages} has the bundled text filled in where the operator's lacks it. */
    public record Loaded(@NotNull ExamsSettings settings, @NotNull ConfigurationNode messages) {
    }

    private static final String CONFIG = "config.yml";
    private static final String MESSAGES = "messages.yml";

    private final Path folder;
    private final Function<String, @Nullable InputStream> bundled;
    private final Consumer<String> warn;

    /**
     * @param folder  the plugin's data folder
     * @param bundled opens a file in the jar, or gives null when it has none of that name
     */
    public ConfigFiles(@NotNull Path folder, @NotNull Function<String, @Nullable InputStream> bundled,
                       @NotNull Consumer<String> warn) {
        this.folder = folder;
        this.bundled = bundled;
        this.warn = warn;
    }

    /** @throws IOException when a file cannot be read or is not valid; only missing files have been written */
    public @NotNull Loaded load() throws IOException {
        ConfigurationNode config = read(CONFIG);
        ConfigurationNode bundledConfig = parse(reference(CONFIG));
        List<String> missing = ConfigKeyGaps.missingKeys(bundledConfig, config);
        if (!missing.isEmpty()) {
            this.warn.accept(CONFIG + " lacks these settings, so their defaults are used: " + String.join(", ", missing)
                    + ". See defaults/" + CONFIG + ".");
        }
        // The defaults are the bundled file's values, filled in as messages are.
        config.mergeFrom(bundledConfig);
        ExamsSettings settings;
        try {
            settings = config.get(ExamsSettings.class);
        } catch (ConfigurateException | IllegalArgumentException ex) {
            throw new IOException(CONFIG + " cannot be used: " + rootMessage(ex), ex);
        }
        if (settings == null) {
            throw new IOException(CONFIG + " is empty");
        }
        ConfigurationNode messages = read(MESSAGES);
        // mergeFrom fills only what the receiver lacks, so the operator's wording wins.
        messages.mergeFrom(parse(reference(MESSAGES)));
        return new Loaded(settings, messages);
    }

    private @NotNull Path reference(@NotNull String name) {
        return this.folder.resolve("defaults").resolve(name);
    }

    /** Writes the copy in {@code defaults/}, and the operator's own file if they have none, and reads theirs. */
    private @NotNull ConfigurationNode read(@NotNull String name) throws IOException {
        Path reference = reference(name);
        Path live = this.folder.resolve(name);
        Files.createDirectories(reference.getParent());
        byte[] bytes = bundledBytes(this.bundled, name);
        Files.write(reference, bytes);
        if (Files.notExists(live)) {
            Files.write(live, bytes);
        }
        return parse(live);
    }

    /** A file in the jar. */
    static byte @NotNull [] bundledBytes(@NotNull Function<String, @Nullable InputStream> bundled, @NotNull String name)
            throws IOException {
        try (InputStream in = bundled.apply(name)) {
            if (in == null) {
                throw new IOException("No " + name + " in the jar");
            }
            return in.readAllBytes();
        }
    }

    /** The innermost message: the record's own check, under Configurate's wrapping. */
    private static @NotNull String rootMessage(@NotNull Throwable failure) {
        Throwable root = failure;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return String.valueOf(root.getMessage());
    }

    static @NotNull ConfigurationNode parse(@NotNull Path file) throws IOException {
        try {
            return yaml().path(file).build().load();
        } catch (ConfigurateException ex) {
            // Its own message names neither the file nor the line; the cause's has the line.
            throw new IOException(file.getFileName() + " cannot be read: "
                    + (ex.getCause() == null ? ex : ex.getCause()).getMessage(), ex);
        }
    }

    static YamlConfigurationLoader.@NotNull Builder yaml() {
        return YamlConfigurationLoader.builder().nodeStyle(NodeStyle.BLOCK);
    }
}
