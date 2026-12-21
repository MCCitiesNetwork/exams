package com.minecraftcitiesnetwork.exams.core.storage;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExamsDatabaseTest {

    // SQLite keeps milliseconds.
    private static final Instant T0 = Instant.parse("2026-12-21T12:00:00.123Z");

    @TempDir
    Path folder;

    private ExamsDatabase database;

    @BeforeEach
    void open() throws SQLException {
        this.database = new ExamsDatabase(this.folder.resolve("exams.db"), Logger.getLogger("test"));
        this.database.migrate();
    }

    @AfterEach
    void close() {
        this.database.close();
    }

    @Test
    void migratingAgainChangesNothing() throws SQLException {
        insertBlock(new ExamBlockEntity(UUID.randomUUID(), 1, 64, -3, "driver", T0));
        this.database.migrate();
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            Assertions.assertEquals(1, session.blockMapper().selectAll().size());
        }
    }

    @Test
    void anExamBlockIsStoredReadAndDeleted() {
        UUID world = UUID.randomUUID();
        ExamBlockEntity examBlock = new ExamBlockEntity(world, -120, 70, 4500, "driver", T0);
        insertBlock(examBlock);
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            Assertions.assertEquals(List.of(examBlock), session.blockMapper().selectAll());
            Assertions.assertEquals(1, session.blockMapper().delete(world, -120, 70, 4500));
            Assertions.assertEquals(0, session.blockMapper().delete(world, -120, 70, 4500));
            Assertions.assertEquals(List.of(), session.blockMapper().selectAll());
        }
    }

    @Test
    void attemptsAreReadBackNewestFirst() {
        UUID player = UUID.randomUUID();
        AttemptRecord first = new AttemptRecord(player, "driver", AttemptOutcome.FAILED, 0.5, T0, T0.plusSeconds(60));
        AttemptRecord second = new AttemptRecord(player, "driver", AttemptOutcome.PASSED, 1.0, T0.plusSeconds(120),
                T0.plusSeconds(180));
        AttemptRecord someoneElse = new AttemptRecord(UUID.randomUUID(), "driver", AttemptOutcome.CANCELLED, 0, T0, T0);
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            for (AttemptRecord attempt : List.of(first, second, someoneElse)) {
                session.attemptMapper().insert(ExamAttemptEntity.of(attempt));
            }
            Assertions.assertEquals(List.of(second, first), session.attemptMapper().selectByPlayer(player, 10)
                    .stream().map(ExamAttemptEntity::toRecord).toList());
            Assertions.assertEquals(List.of(second), session.attemptMapper().selectByPlayer(player, 1)
                    .stream().map(ExamAttemptEntity::toRecord).toList());
        }
    }

    @Test
    void theDatabaseAddsUpAPlayersAttemptsAsFoldingThemWould() {
        UUID player = UUID.randomUUID();
        List<AttemptRecord> attempts = List.of(
                new AttemptRecord(player, "driver", AttemptOutcome.FAILED, 40, T0, T0.plusSeconds(60)),
                new AttemptRecord(player, "driver", AttemptOutcome.PASSED, 90, T0, T0.plusSeconds(120)),
                new AttemptRecord(player, "driver", AttemptOutcome.CANCELLED, 100, T0, T0.plusSeconds(180)),
                new AttemptRecord(player, "pilot", AttemptOutcome.ABANDONED, 0, T0, T0.plusSeconds(60)));
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            attempts.forEach(attempt -> session.attemptMapper().insert(ExamAttemptEntity.of(attempt)));
            PlayerRecord summed = PlayerRecord.ofSummaries(session.attemptMapper().selectSummaries(player).stream()
                    .collect(Collectors.toMap(ExamSummaryEntity::examId, ExamSummaryEntity::toRecord)));
            PlayerRecord folded = PlayerRecord.of(attempts);
            for (String exam : List.of("driver", "pilot", "never")) {
                Assertions.assertEquals(folded.exam(exam), summed.exam(exam), exam);
            }
        }
    }

    private void insertBlock(ExamBlockEntity examBlock) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            Assertions.assertEquals(1, session.blockMapper().insert(examBlock));
        }
    }
}
