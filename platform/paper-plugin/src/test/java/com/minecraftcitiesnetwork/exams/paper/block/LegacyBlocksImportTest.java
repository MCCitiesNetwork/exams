package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacyBlocksImportTest {

    private static final UUID WORLD = UUID.fromString("6f1a3c1e-0000-4000-8000-000000000001");
    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    /** What 1.x's Gson wrote: a list of positions with the world as a UUID string. */
    private static final String LEGACY = """
            [
              {"position": {"world": "6f1a3c1e-0000-4000-8000-000000000001", "x": 10, "y": 64, "z": -3}, "examName": "driver"},
              {"position": {"world": "6f1a3c1e-0000-4000-8000-000000000001", "x": 11, "y": 64, "z": -3}, "examName": "chef"}
            ]
            """;

    @TempDir
    Path folder;

    private final List<String> warnings = new ArrayList<>();

    private LegacyBlocksImport importer(ExamBlockStore store) {
        return new LegacyBlocksImport(this.folder, store, () -> NOW, this.warnings::add);
    }

    @Test
    void importsTriggersJsonAndRenamesIt() throws IOException {
        Files.writeString(this.folder.resolve("triggers.json"), LEGACY);
        MemoryExamBlockStore store = new MemoryExamBlockStore();
        Assertions.assertEquals(2, importer(store).run());
        Assertions.assertEquals(List.of(
                new ExamBlockEntity(WORLD, 10, 64, -3, "driver", NOW),
                new ExamBlockEntity(WORLD, 11, 64, -3, "chef", NOW)), store.all());
        Assertions.assertTrue(Files.notExists(this.folder.resolve("triggers.json")));
        Assertions.assertTrue(Files.exists(this.folder.resolve("triggers.json.imported")));
    }

    @Test
    void fallsBackToSignsJson() throws IOException {
        Files.writeString(this.folder.resolve("signs.json"), LEGACY);
        MemoryExamBlockStore store = new MemoryExamBlockStore();
        Assertions.assertEquals(2, importer(store).run());
        Assertions.assertTrue(Files.exists(this.folder.resolve("signs.json.imported")));
    }

    @Test
    void anOldSignsJsonBesideTriggersJsonIsNeverImported() throws IOException {
        Path signs = this.folder.resolve("signs.json");
        Files.writeString(this.folder.resolve("triggers.json"), "[]");
        Files.writeString(signs, LEGACY);
        MemoryExamBlockStore store = new MemoryExamBlockStore();
        Assertions.assertEquals(0, importer(store).run());
        Assertions.assertEquals(0, importer(store).run());
        Assertions.assertEquals(List.of(), store.all());

        // Left by an import that did not yet put it away.
        Files.writeString(signs, LEGACY);
        Assertions.assertEquals(0, importer(store).run());
        Assertions.assertEquals(List.of(), store.all());
    }

    @Test
    void nothingToImportIsNotAnError() throws IOException {
        Assertions.assertEquals(0, importer(new MemoryExamBlockStore()).run());
        Assertions.assertEquals(List.of(), this.warnings);
    }

    @Test
    void theLastEntryForAPositionWinsAsItDidIn1x() throws IOException {
        Files.writeString(this.folder.resolve("triggers.json"), """
                [
                  {"position": {"world": "6f1a3c1e-0000-4000-8000-000000000001", "x": 1, "y": 2, "z": 3}, "examName": "driver"},
                  {"position": {"world": "6f1a3c1e-0000-4000-8000-000000000001", "x": 1, "y": 2, "z": 3}, "examName": "chef"}
                ]
                """);
        MemoryExamBlockStore store = new MemoryExamBlockStore();
        Assertions.assertEquals(1, importer(store).run());
        Assertions.assertEquals("chef", store.all().getFirst().examId());
    }

    @Test
    void malformedEntriesAreSkippedWithAWarning() throws IOException {
        Files.writeString(this.folder.resolve("triggers.json"), """
                [
                  {"position": {"world": "not-a-uuid", "x": 1, "y": 2, "z": 3}, "examName": "driver"},
                  {"position": {"world": "6f1a3c1e-0000-4000-8000-000000000001", "x": 1, "y": 2, "z": 3}}
                ]
                """);
        Assertions.assertEquals(0, importer(new MemoryExamBlockStore()).run());
        Assertions.assertEquals(2, this.warnings.size(), this.warnings.toString());
    }

    @Test
    void aFileThatIsNotJsonIsLeftInPlaceAndThrows() throws IOException {
        Files.writeString(this.folder.resolve("triggers.json"), "{ not json");
        IOException thrown = Assertions.assertThrows(IOException.class, () -> importer(new MemoryExamBlockStore()).run());
        Assertions.assertTrue(thrown.getMessage().contains("triggers.json"), thrown.getMessage());
        Assertions.assertTrue(Files.exists(this.folder.resolve("triggers.json")));
    }

    @Test
    void anEmptyFileHoldsNoExamBlocksAsIn1x() throws IOException {
        for (String name : List.of("signs.json", "triggers.json")) {
            Files.writeString(this.folder.resolve(name), "");
            Assertions.assertEquals(0, importer(new MemoryExamBlockStore()).run());
            Assertions.assertTrue(this.warnings.getLast().contains(name + " is empty"), this.warnings.toString());
            Assertions.assertTrue(Files.notExists(this.folder.resolve(name)));
            Assertions.assertTrue(Files.exists(this.folder.resolve(name + ".imported")));
        }
        Assertions.assertEquals(2, this.warnings.size());
    }

    @Test
    void aFailedInsertLeavesTheFileForTheNextStart() throws IOException {
        Files.writeString(this.folder.resolve("triggers.json"), LEGACY);
        MemoryExamBlockStore store = new MemoryExamBlockStore();
        store.failWrites = true;
        Assertions.assertThrows(IOException.class, () -> importer(store).run());
        Assertions.assertTrue(Files.exists(this.folder.resolve("triggers.json")));
    }

    @Test
    void anImportedPositionTheDatabaseAlreadyHasIsKept() throws IOException {
        Files.writeString(this.folder.resolve("triggers.json"), LEGACY);
        MemoryExamBlockStore store = new MemoryExamBlockStore();
        store.insert(new ExamBlockEntity(WORLD, 10, 64, -3, "pilot", NOW));
        Assertions.assertEquals(1, importer(store).run());
        Assertions.assertEquals("pilot", store.find(new ExamBlockPosition(WORLD, 10, 64, -3)).orElseThrow().examId());
    }
}
