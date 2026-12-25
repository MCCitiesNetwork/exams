package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HistoryServiceTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-21T12:00:00Z");

    private final MemoryAttemptStore store = new MemoryAttemptStore();
    private final List<Runnable> pendingIo = new ArrayList<>();
    private final Executor io = this.pendingIo::add;
    private final List<String> warnings = new ArrayList<>();
    private final List<Runnable> retries = new ArrayList<>();
    private final HistoryService service = new HistoryService(this.store, this.io, this.retries::add, Runnable::run,
            this.warnings::add);

    private void runIo() {
        while (!this.pendingIo.isEmpty()) {
            this.pendingIo.removeFirst().run();
        }
    }

    private static AttemptRecord attempt(AttemptOutcome outcome, double score, int minute) {
        return new AttemptRecord(PLAYER, "driver", outcome, score, T0.plusSeconds(minute * 60L - 30),
                T0.plusSeconds(minute * 60L));
    }

    @Test
    void aRecordIsUnknownUntilLoaded() {
        this.store.insert(attempt(AttemptOutcome.PASSED, 90, 1));
        this.service.load(PLAYER);
        Assertions.assertTrue(this.service.recordOf(PLAYER).isEmpty());
        runIo();
        Assertions.assertTrue(this.service.recordOf(PLAYER).orElseThrow().exam("driver").passed());
    }

    @Test
    void recordingUpdatesMemoryBeforeTheWriteCompletes() {
        this.service.load(PLAYER);
        runIo();
        this.service.record(attempt(AttemptOutcome.FAILED, 40, 1));
        Assertions.assertEquals(1, this.service.recordOf(PLAYER).orElseThrow().exam("driver").attempts());
        Assertions.assertTrue(this.store.rows.isEmpty());
        runIo();
        Assertions.assertEquals(1, this.store.rows.size());
    }

    @Test
    void anAttemptRecordedWhileLoadingIsNotLost() {
        this.service.load(PLAYER);
        this.service.record(attempt(AttemptOutcome.FAILED, 40, 1));
        runIo();
        Assertions.assertEquals(1, this.service.recordOf(PLAYER).orElseThrow().exam("driver").attempts());
    }

    @Test
    void forgettingDropsTheRecordButAnAttemptAfterIsStillWritten() {
        this.service.load(PLAYER);
        runIo();
        this.service.forget(PLAYER);
        Assertions.assertTrue(this.service.recordOf(PLAYER).isEmpty());
        this.service.record(attempt(AttemptOutcome.ABANDONED, 0, 1));
        runIo();
        Assertions.assertTrue(this.service.recordOf(PLAYER).isEmpty());
        Assertions.assertEquals(1, this.store.rows.size());
    }

    @Test
    void aLoadAfterForgetWhileTheFirstLoadIsRunningDoesNotKeepAStaleRecord() {
        this.service.load(PLAYER);
        this.service.forget(PLAYER);
        runIo();
        Assertions.assertTrue(this.service.recordOf(PLAYER).isEmpty());
    }

    @Test
    void aLoadThatFailedIsTriedAgain() {
        this.store.insert(attempt(AttemptOutcome.PASSED, 90, 1));
        this.store.failReads = true;
        this.service.load(PLAYER);
        runIo();
        Assertions.assertTrue(this.service.recordOf(PLAYER).isEmpty());
        Assertions.assertEquals(1, this.warnings.size());

        this.store.failReads = false;
        this.service.loadIfMissing(PLAYER);
        runIo();
        Assertions.assertTrue(this.service.recordOf(PLAYER).orElseThrow().exam("driver").passed());
    }

    @Test
    void aRecordThatIsThereOrOnItsWayIsNotLoadedAgain() {
        this.service.load(PLAYER);
        this.service.loadIfMissing(PLAYER);
        Assertions.assertEquals(1, this.pendingIo.size());
        runIo();
        this.service.loadIfMissing(PLAYER);
        Assertions.assertTrue(this.pendingIo.isEmpty());
    }

    @Test
    void aFailedWriteIsLoggedAndKeptInMemory() {
        this.service.load(PLAYER);
        runIo();
        this.store.failWrites = true;
        this.service.record(attempt(AttemptOutcome.PASSED, 100, 1));
        runIo();
        Assertions.assertTrue(this.service.recordOf(PLAYER).orElseThrow().exam("driver").passed());
        Assertions.assertEquals(1, this.warnings.size());
    }

    @Test
    void recentListsNewestFirst() {
        this.store.insert(attempt(AttemptOutcome.FAILED, 40, 1));
        this.store.insert(attempt(AttemptOutcome.PASSED, 90, 2));
        var recent = this.service.recent(PLAYER, 10);
        runIo();
        Assertions.assertEquals(AttemptOutcome.PASSED, recent.join().getFirst().outcome());
    }

    @Test
    void recentAnswersOnTheMainThreadWhenTheReadFailsToo() {
        List<Runnable> mainThread = new ArrayList<>();
        HistoryService history = new HistoryService(this.store, this.io, this.retries::add, mainThread::add, this.warnings::add);
        this.store.failReads = true;
        var recent = history.recent(PLAYER, 10);
        runIo();
        Assertions.assertFalse(recent.isDone());
        mainThread.removeFirst().run();
        Assertions.assertTrue(recent.isCompletedExceptionally());
    }

    @Test
    void sqlStoreReadsEveryAttemptWithANegativeLimit(@TempDir Path folder) throws Exception {
        try (ExamsDatabase database = new ExamsDatabase(folder.resolve("exams.db"), Logger.getAnonymousLogger())) {
            database.migrate();
            SqlAttemptStore sql = new SqlAttemptStore(database);
            for (int minute = 1; minute <= 3; minute++) {
                sql.insert(attempt(AttemptOutcome.FAILED, 10 * minute, minute));
            }
            Assertions.assertEquals(3, sql.byPlayer(PLAYER, 10).size());
            Assertions.assertEquals(30.0, sql.byPlayer(PLAYER, 1).getFirst().percent());
        }
    }

    /** A pass whose write fails, after which its player leaves. */
    private void passWhileTheDatabaseFails() {
        this.service.load(PLAYER);
        runIo();
        this.store.failWrites = true;
        this.service.record(attempt(AttemptOutcome.PASSED, 100, 1));
        runIo();
        this.service.forget(PLAYER);
    }

    @Test
    void aFailedWriteIsTriedUntilItWorksAndWarnedAboutOnce() {
        passWhileTheDatabaseFails();
        this.retries.removeFirst().run();
        Assertions.assertEquals(1, this.retries.size());
        this.store.failWrites = false;
        this.retries.removeFirst().run();
        Assertions.assertEquals(1, this.store.rows.size());
        Assertions.assertEquals(List.of(), this.retries);
        Assertions.assertEquals(1, this.warnings.size());
    }

    @Test
    void aPassNotYetWrittenStillCountsAfterARejoin() {
        passWhileTheDatabaseFails();
        this.service.load(PLAYER);
        var recent = this.service.recent(PLAYER, 10);
        runIo();
        Assertions.assertTrue(this.service.recordOf(PLAYER).orElseThrow().exam("driver").passed());
        Assertions.assertEquals(1, recent.join().size());
    }

    @Test
    void aStopWritesWhatIsLeftOrSaysWhatIsLost() {
        passWhileTheDatabaseFails();
        this.service.finish();
        runIo();
        Assertions.assertTrue(this.warnings.getLast().startsWith("Lost an attempt at driver by " + PLAYER), this.warnings.toString());
        this.store.failWrites = false;
        this.service.finish();
        runIo();
        Assertions.assertEquals(1, this.store.rows.size());
        Assertions.assertEquals(2, this.warnings.size());
    }
}
