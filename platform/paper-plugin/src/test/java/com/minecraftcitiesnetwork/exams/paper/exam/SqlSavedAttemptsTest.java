package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqlSavedAttemptsTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @TempDir
    Path folder;

    private final List<String> warnings = new ArrayList<>();
    private final List<Runnable> retries = new ArrayList<>();
    private ExamsDatabase database;
    private SqlSavedAttempts attempts;

    @BeforeEach
    void setUp() throws Exception {
        this.database = new ExamsDatabase(this.folder.resolve("exams.db"), Logger.getAnonymousLogger());
        this.database.migrate();
        this.attempts = new SqlSavedAttempts(this.database, Runnable::run, this.retries::add, this.warnings::add);
    }

    @AfterEach
    void tearDown() {
        this.database.close();
    }

    private static SavedAttempt attempt(String exam) {
        return new SavedAttempt(PLAYER, exam, exam, "f", null, 50, 79, "0:0,1", 1, 0, 0, Instant.parse("2026-12-22T12:00:00Z"), null);
    }

    /** With its table away, every read and write fails at once, as they do on a lock after a wait. */
    private void rename(String from, String to) throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + this.folder.resolve("exams.db"));
             Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE " + from + " RENAME TO " + to);
        }
    }

    /** The attempt is saved, and its delete fails. */
    private void endWhileTheDatabaseFails() throws SQLException {
        this.attempts.save(attempt("driver"));
        rename("OpenAttempt", "Away");
        this.attempts.delete(PLAYER);
        Assertions.assertEquals(1, this.warnings.size(), this.warnings.toString());
    }

    private void retry() {
        this.retries.removeFirst().run();
    }

    @Test
    void aDeleteThatFailedIsTriedUntilItWorks() throws SQLException {
        endWhileTheDatabaseFails();
        retry();
        Assertions.assertEquals(1, this.retries.size());
        Assertions.assertEquals(1, this.warnings.size(), "warned about once");
        rename("Away", "OpenAttempt");
        Assertions.assertEquals(1, this.attempts.all().size());
        retry();
        Assertions.assertEquals(List.of(), this.attempts.all());
        Assertions.assertEquals(List.of(), this.retries);
    }

    @Test
    void aStopTriesItOnceMore() throws SQLException {
        endWhileTheDatabaseFails();
        rename("Away", "OpenAttempt");
        this.attempts.finish();
        Assertions.assertEquals(List.of(), this.attempts.all());
        Assertions.assertEquals(1, this.warnings.size());
    }

    @Test
    void aStopThatStillCannotDeleteItSaysWhatWillHappen() throws SQLException {
        endWhileTheDatabaseFails();
        this.attempts.finish();
        Assertions.assertTrue(this.warnings.getLast().contains("comes back when they next join"), this.warnings.toString());
    }

    @Test
    void aNewAttemptSavedOverTheEndedOneIsNotDeletedByTheRetry() throws SQLException {
        endWhileTheDatabaseFails();
        rename("Away", "OpenAttempt");
        this.attempts.save(attempt("pilot"));
        retry();
        Assertions.assertEquals(List.of("pilot"), this.attempts.all().stream().map(SavedAttempt::examId).toList());
    }
}
