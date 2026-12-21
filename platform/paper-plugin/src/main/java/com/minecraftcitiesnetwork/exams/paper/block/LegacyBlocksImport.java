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
 */
public final class LegacyBlocksImport {

    private static final String[] FILES = {"triggers.json", "signs.json"};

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
        Files.move(file, file.resolveSibling(name + ".imported"), StandardCopyOption.REPLACE_EXISTING);
        return inserted;
    }

    private @Nullable Path source() {
        for (String name : FILES) {
            Path file = this.folder.resolve(name);
            if (Files.isRegularFile(file)) {
                return file;
            }
        }
        return null;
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
