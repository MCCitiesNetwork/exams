package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExamBlockServiceTest {

    private static final UUID WORLD = UUID.randomUUID();
    private static final ExamBlockPosition HERE = new ExamBlockPosition(WORLD, 1, 64, 1);
    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    private final MemoryExamBlockStore store = new MemoryExamBlockStore();
    /** IO work waits here until the test runs it, so the in-between state can be checked. */
    private final List<Runnable> pendingIo = new ArrayList<>();
    private final Executor io = this.pendingIo::add;
    private final ExamBlockService service = new ExamBlockService(this.store, this.io, Runnable::run, () -> NOW);

    private void runIo() {
        List<Runnable> tasks = new ArrayList<>(this.pendingIo);
        this.pendingIo.clear();
        tasks.forEach(Runnable::run);
    }

    @Test
    void loadIndexesEveryStoredBlock() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        Assertions.assertEquals(Optional.of("driver"), this.service.examAt(HERE));
        Assertions.assertEquals(Optional.empty(), this.service.examAt(new ExamBlockPosition(WORLD, 2, 64, 1)));
    }

    @Test
    void aCreatedBlockWorksAtOnceAndIsStored() {
        var result = this.service.create(HERE, "driver");
        Assertions.assertEquals(Optional.of("driver"), this.service.examAt(HERE));
        Assertions.assertFalse(result.isDone());
        runIo();
        Assertions.assertEquals(new ExamBlockService.CreateResult.Created(), result.join());
        Assertions.assertEquals("driver", this.store.find(HERE).orElseThrow().examId());
    }

    @Test
    void creatingTwiceRefusesTheSecondEvenBeforeTheFirstIsStored() {
        this.service.create(HERE, "driver");
        var second = this.service.create(HERE, "chef");
        Assertions.assertEquals(new ExamBlockService.CreateResult.AlreadyExists("driver"), second.join());
        runIo();
        Assertions.assertEquals("driver", this.store.find(HERE).orElseThrow().examId());
    }

    @Test
    void aFailedInsertTakesTheBlockBackOut() {
        this.store.failWrites = true;
        var result = this.service.create(HERE, "driver");
        runIo();
        Assertions.assertInstanceOf(ExamBlockService.CreateResult.Failed.class, result.join());
        Assertions.assertEquals(Optional.empty(), this.service.examAt(HERE));
    }

    @Test
    void removeStopsTheBlockAtOnceAndDeletesIt() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        var result = this.service.remove(HERE);
        Assertions.assertEquals(Optional.empty(), this.service.examAt(HERE));
        runIo();
        Assertions.assertEquals(new ExamBlockService.RemoveResult.Removed("driver"), result.join());
        Assertions.assertTrue(this.store.find(HERE).isEmpty());
    }

    @Test
    void removingABlockThatStartsNothingSaysSo() {
        Assertions.assertEquals(new ExamBlockService.RemoveResult.NotAnExamBlock(), this.service.remove(HERE).join());
        Assertions.assertTrue(this.pendingIo.isEmpty());
    }

    @Test
    void aFailedDeletePutsTheBlockBack() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        this.store.failWrites = true;
        var result = this.service.remove(HERE);
        runIo();
        Assertions.assertInstanceOf(ExamBlockService.RemoveResult.Failed.class, result.join());
        Assertions.assertEquals(Optional.of("driver"), this.service.examAt(HERE));
    }

    @Test
    void sqlStoreRoundTripsThroughSqlite(@TempDir Path folder) throws Exception {
        try (var database = new ExamsDatabase(folder.resolve("exams.db"),
                Logger.getAnonymousLogger())) {
            database.migrate();
            SqlExamBlockStore sql = new SqlExamBlockStore(database);
            ExamBlockEntity driver = new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW);
            sql.insert(driver);
            Assertions.assertEquals(1, sql.insertMissing(List.of(driver, new ExamBlockEntity(WORLD, 2, 64, 1, "chef", NOW))));
            Assertions.assertEquals(2, sql.all().size());
            Assertions.assertTrue(sql.delete(HERE));
            Assertions.assertFalse(sql.delete(HERE));
        }
    }
}
