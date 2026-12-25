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
    private static final UUID PLAYER = UUID.randomUUID();

    /** Allows everything until told to cancel; records what it was asked. */
    private static final class RecordingEvents implements ExamBlockEvents {
        final List<String> asked = new ArrayList<>();
        boolean cancel;

        @Override
        public boolean allowCreate(ExamBlockPosition position, UUID player, String examId) {
            this.asked.add("create " + examId);
            return !this.cancel;
        }

        @Override
        public boolean allowRemove(ExamBlockPosition position, UUID player, String examId) {
            this.asked.add("remove " + examId);
            return !this.cancel;
        }
    }

    private final RecordingEvents events = new RecordingEvents();
    private final ExamBlockService service = new ExamBlockService(this.store, this.events, this.io, Runnable::run, () -> NOW);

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
        var created = Assertions.assertInstanceOf(ExamBlockService.CreateResult.Created.class,
                this.service.create(HERE, PLAYER, "driver"));
        Assertions.assertEquals(Optional.of("driver"), this.service.examAt(HERE));
        Assertions.assertFalse(created.stored().isDone());
        runIo();
        created.stored().join();
        Assertions.assertEquals("driver", this.store.find(HERE).orElseThrow().examId());
    }

    @Test
    void creatingTwiceRefusesTheSecondEvenBeforeTheFirstIsStored() {
        this.service.create(HERE, PLAYER, "driver");
        var second = this.service.create(HERE, PLAYER, "chef");
        Assertions.assertEquals(new ExamBlockService.CreateResult.AlreadyExists(), second);
        runIo();
        Assertions.assertEquals("driver", this.store.find(HERE).orElseThrow().examId());
    }

    @Test
    void aFailedInsertTakesTheBlockBackOut() {
        this.store.failWrites = true;
        var created = Assertions.assertInstanceOf(ExamBlockService.CreateResult.Created.class,
                this.service.create(HERE, PLAYER, "driver"));
        runIo();
        Assertions.assertTrue(created.stored().isCompletedExceptionally());
        Assertions.assertEquals(Optional.empty(), this.service.examAt(HERE));
    }

    @Test
    void removeStopsTheBlockAtOnceAndDeletesIt() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        var removed = Assertions.assertInstanceOf(ExamBlockService.RemoveResult.Removed.class, this.service.remove(HERE, PLAYER));
        Assertions.assertEquals(Optional.empty(), this.service.examAt(HERE));
        runIo();
        removed.deleted().join();
        Assertions.assertTrue(this.store.find(HERE).isEmpty());
    }

    @Test
    void removingABlockThatStartsNothingSaysSo() {
        Assertions.assertEquals(new ExamBlockService.RemoveResult.NotAnExamBlock(), this.service.remove(HERE, PLAYER));
        Assertions.assertTrue(this.pendingIo.isEmpty());
    }

    @Test
    void aFailedDeletePutsTheBlockBack() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        this.store.failWrites = true;
        var removed = Assertions.assertInstanceOf(ExamBlockService.RemoveResult.Removed.class, this.service.remove(HERE, PLAYER));
        runIo();
        Assertions.assertTrue(removed.deleted().isCompletedExceptionally());
        Assertions.assertEquals(Optional.of("driver"), this.service.examAt(HERE));
    }

    @Test
    void aCancelledCreateChangesNothing() {
        this.events.cancel = true;
        Assertions.assertEquals(new ExamBlockService.CreateResult.Cancelled(), this.service.create(HERE, PLAYER, "driver"));
        Assertions.assertEquals(Optional.empty(), this.service.examAt(HERE));
        Assertions.assertTrue(this.pendingIo.isEmpty());
    }

    @Test
    void aCancelledRemoveKeepsTheBlock() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        this.events.cancel = true;
        Assertions.assertEquals(new ExamBlockService.RemoveResult.Cancelled(), this.service.remove(HERE, PLAYER));
        Assertions.assertEquals(Optional.of("driver"), this.service.examAt(HERE));
        Assertions.assertTrue(this.pendingIo.isEmpty());
    }

    @Test
    void askingWhetherABlockMayBreakChangesNothing() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        Assertions.assertTrue(this.service.mayBreak(HERE, PLAYER));
        this.events.cancel = true;
        Assertions.assertFalse(this.service.mayBreak(HERE, PLAYER));
        Assertions.assertEquals(List.of("remove driver", "remove driver"), this.events.asked);
        Assertions.assertEquals(Optional.of("driver"), this.service.examAt(HERE));
        Assertions.assertTrue(this.pendingIo.isEmpty());
    }

    @Test
    void aBrokenBlockIsDeletedWithoutAskingAgain() {
        this.store.insert(new ExamBlockEntity(WORLD, 1, 64, 1, "driver", NOW));
        this.service.load();
        var deleted = this.service.broken(HERE).orElseThrow();
        Assertions.assertEquals(Optional.empty(), this.service.examAt(HERE));
        runIo();
        deleted.join();
        Assertions.assertTrue(this.store.find(HERE).isEmpty());
        Assertions.assertEquals(List.of(), this.events.asked);
        Assertions.assertTrue(this.service.broken(HERE).isEmpty());
    }

    @Test
    void noEventFiresForABlockThatIsAlreadyThereOrNotThere() {
        this.service.create(HERE, PLAYER, "driver");
        this.service.create(HERE, PLAYER, "chef");
        this.service.remove(new ExamBlockPosition(WORLD, 9, 64, 9), PLAYER);
        Assertions.assertEquals(List.of("create driver"), this.events.asked);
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
            sql.delete(HERE);
            sql.delete(HERE);
            Assertions.assertEquals(List.of("chef"), sql.all().stream().map(ExamBlockEntity::examId).toList());
        }
    }
}
