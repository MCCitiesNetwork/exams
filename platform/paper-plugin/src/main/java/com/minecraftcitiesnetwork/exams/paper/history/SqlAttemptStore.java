package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.storage.ExamAttemptEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.SqlSessionWrapper;
import java.util.List;
import java.util.UUID;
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
            // SQLite reads LIMIT -1 as no limit.
            return session.attemptMapper().selectByPlayer(player, limit < 0 ? -1 : limit).stream()
                    .map(ExamAttemptEntity::toRecord)
                    .toList();
        }
    }

    @Override
    public void insert(@NotNull AttemptRecord attempt) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            session.attemptMapper().insert(ExamAttemptEntity.of(attempt));
        }
    }
}
