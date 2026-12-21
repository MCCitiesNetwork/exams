package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import com.minecraftcitiesnetwork.exams.core.storage.ExamAttemptEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamSummaryEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.SqlSessionWrapper;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** Attempts in the ExamAttempt table. */
public final class SqlAttemptStore implements AttemptStore {

    private final ExamsDatabase database;

    public SqlAttemptStore(@NotNull ExamsDatabase database) {
        this.database = database;
    }

    @Override
    public @NotNull List<AttemptRecord> byPlayer(@NotNull UUID player, int limit) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            return session.attemptMapper().selectByPlayer(player, limit).stream()
                    .map(ExamAttemptEntity::toRecord)
                    .toList();
        }
    }

    /** Added up by the database, one row per exam, so a long history is not read row by row. */
    @Override
    public @NotNull PlayerRecord recordOf(@NotNull UUID player) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            return PlayerRecord.ofSummaries(session.attemptMapper().selectSummaries(player).stream()
                    .collect(Collectors.toMap(ExamSummaryEntity::examId, ExamSummaryEntity::toRecord)));
        }
    }

    @Override
    public void insert(@NotNull AttemptRecord attempt) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            session.attemptMapper().insert(ExamAttemptEntity.of(attempt));
        }
    }
}
