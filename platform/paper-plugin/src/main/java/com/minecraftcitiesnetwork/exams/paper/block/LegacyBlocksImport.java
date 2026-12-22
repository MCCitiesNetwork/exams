package com.minecraftcitiesnetwork.exams.paper.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Moves 1.x's exam blocks into the database once: from triggers.json, or signs.json before that.
 * The file is renamed to {@code <name>.imported} only after the rows are committed, so a failed
 * import runs again on the next start. Blocks: call it off the main thread.
 *
 * <p>1.x left signs.json behind when it moved to triggers.json, so beside one it is out of date: it
 * holds exam blocks removed since, and is never imported.
 */
public final class LegacyBlocksImport {

    private static final String TRIGGERS = "triggers.json";
    private static final String SIGNS = "signs.json";
    private static final String IMPORTED = ".imported";

    private final Path folder;
    private final ExamBlockStore store;
    private final Supplier<Instant> clock;
    private final Consumer<String> warn;

    public LegacyBlocksImport(@NotNull Path folder, @NotNull ExamBlockStore store, @NotNull Supplier<Instant> clock,
                              @NotNull Consumer<String> warn) {
        this.folder = folder;
        this.store = store;
        this.clock = clock;
        this.warn = warn;
    }

    /** @return how many exam blocks were added; positions the database already has keep theirs */
    public int run() throws IOException {
        Path file = source();
        if (file == null) {
            return 0;
        }
        String name = file.getFileName().toString();
        JsonElement root;
        try {
            root = JsonParser.parseString(Files.readString(file));
        } catch (JsonParseException ex) {
            throw new IOException(name + " is not valid JSON, so its exam blocks were not imported: " + ex.getMessage(), ex);
        }
        if (root.isJsonNull()) {
            // What a crash or a full disk leaves of a file 1.x was writing. 1.x read it as no exam blocks.
            this.warn.accept(name + " is empty, so no exam blocks were imported from it");
            root = new JsonArray();
        }
        if (!root.isJsonArray()) {
            throw new IOException(name + " is not a list of exam blocks, so nothing was imported");
        }
        Instant now = this.clock.get();
        // 1.x kept these in a map, so a later entry for the same position replaced an earlier one.
        Map<ExamBlockPosition, ExamBlockEntity> examBlocks = new LinkedHashMap<>();
        JsonArray entries = root.getAsJsonArray();
        for (int i = 0; i < entries.size(); i++) {
            ExamBlockEntity examBlock = entry(entries.get(i), now);
            if (examBlock == null) {
                this.warn.accept("Skipped entry " + (i + 1) + " of " + name + ": it is not a block position and exam name");
            } else {
                examBlocks.put(examBlock.position(), examBlock);
            }
        }
        int inserted;
        try {
            inserted = this.store.insertMissing(new ArrayList<>(examBlocks.values()));
        } catch (RuntimeException ex) {
            throw new IOException("The exam blocks in " + name + " could not be stored; the import runs again on the next start", ex);
        }
        // The outdated one first: should this stop half way, triggers.json is still there to be taken again.
        retire(this.folder.resolve(SIGNS));
        retire(file);
        return inserted;
    }

    private static void retire(@NotNull Path file) throws IOException {
        if (Files.isRegularFile(file)) {
            Files.move(file, file.resolveSibling(file.getFileName() + IMPORTED), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private @Nullable Path source() {
        Path triggers = this.folder.resolve(TRIGGERS);
        if (Files.isRegularFile(triggers)) {
            return triggers;
        }
        Path signs = this.folder.resolve(SIGNS);
        return Files.isRegularFile(signs) && Files.notExists(this.folder.resolve(TRIGGERS + IMPORTED)) ? signs : null;
    }

    private static @Nullable ExamBlockEntity entry(@NotNull JsonElement element, @NotNull Instant now) {
        try {
            JsonObject entry = element.getAsJsonObject();
            JsonObject position = entry.getAsJsonObject("position");
            String examId = entry.get("examName").getAsString();
            return new ExamBlockEntity(UUID.fromString(position.get("world").getAsString()), position.get("x").getAsInt(),
                    position.get("y").getAsInt(), position.get("z").getAsInt(), examId, now);
        } catch (RuntimeException ex) {
            // Gson throws IllegalStateException, ClassCastException or NullPointerException for a wrong
            // shape, and UUID.fromString IllegalArgumentException: all mean the same, a bad entry.
            return null;
        }
    }
}
