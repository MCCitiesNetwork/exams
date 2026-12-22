package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.OpenAttemptEntity;
import com.minecraftcitiesnetwork.exams.core.storage.OpenAttemptMapper;
import com.minecraftcitiesnetwork.exams.core.storage.SqlSessionWrapper;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/**
 * Open attempts in the OpenAttempt table, written on the IO thread. That thread runs one task at a
 * time in order, so a delete is never overtaken by the save before it. A failure is warned about
 * and the attempt carries on: it then does not survive a restart.
 */
public final class SqlSavedAttempts implements SavedAttempts {

    private final ExamsDatabase database;
    private final Executor io;
    private final Consumer<String> warn;

    public SqlSavedAttempts(@NotNull ExamsDatabase database, @NotNull Executor io, @NotNull Consumer<String> warn) {
        this.database = database;
        this.io = io;
        this.warn = warn;
    }

    /** Every attempt left open by the last stop or crash. Blocks: call it at startup. */
    public @NotNull List<SavedAttempt> all() {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            return session.openAttemptMapper().selectAll().stream().map(OpenAttemptEntity::toSaved).toList();
        }
    }

    @Override
    public void save(@NotNull SavedAttempt attempt) {
        write(mapper -> mapper.upsert(OpenAttemptEntity.of(attempt)), "Could not save the open attempt at " + attempt.examId()
                + " by " + attempt.playerId() + " (question " + (attempt.questionIndex() + 1) + "), so a restart would lose it");
    }

    @Override
    public void delete(@NotNull UUID player) {
        write(mapper -> mapper.delete(player), "Could not delete the saved attempt of " + player
                + ", so it may come back after a restart");
    }

    private void write(@NotNull Consumer<OpenAttemptMapper> write, @NotNull String failed) {
        CompletableFuture.runAsync(() -> {
            try (SqlSessionWrapper session = this.database.openSession(true)) {
                write.accept(session.openAttemptMapper());
            }
        }, this.io).exceptionally(failure -> {
            this.warn.accept(failed + ": " + failure.getMessage());
            return null;
        });
    }
}
