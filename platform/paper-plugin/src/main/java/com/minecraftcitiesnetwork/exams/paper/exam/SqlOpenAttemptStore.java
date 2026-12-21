package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.OpenAttemptEntity;
import com.minecraftcitiesnetwork.exams.core.storage.SqlSessionWrapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/** Open attempts in the OpenAttempt table. */
public final class SqlOpenAttemptStore implements OpenAttemptStore {

    private final ExamsDatabase database;
    private final Consumer<String> warn;

    public SqlOpenAttemptStore(@NotNull ExamsDatabase database, @NotNull Consumer<String> warn) {
        this.database = database;
        this.warn = warn;
    }

    @Override
    public void save(@NotNull SavedAttempt attempt) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            session.openAttemptMapper().upsert(OpenAttemptEntity.of(attempt));
        }
    }

    @Override
    public void delete(@NotNull UUID player) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            session.openAttemptMapper().delete(player);
        }
    }

    @Override
    public @NotNull List<SavedAttempt> all() {
        List<OpenAttemptEntity> rows;
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            rows = session.openAttemptMapper().selectAll();
        }
        List<SavedAttempt> saved = new ArrayList<>(rows.size());
        for (OpenAttemptEntity row : rows) {
            try {
                saved.add(row.toSaved());
            } catch (IllegalArgumentException ex) {
                this.warn.accept("The saved attempt at " + row.examId() + " by " + row.playerUuid()
                        + " cannot be read, so it will be cancelled and its fee refunded: " + ex.getMessage());
                saved.add(new SavedAttempt(row.playerUuid(), row.examId(), row.examName(), "", row.feeAccount(), row.fee(),
                        row.passPercentage(), List.of(), 0, 0, row.startedTime(),
                        row.timeLeftMillis() == null ? null : Duration.ofMillis(row.timeLeftMillis())));
            }
        }
        return saved;
    }
}
