package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.OpenAttemptEntity;
import com.minecraftcitiesnetwork.exams.core.storage.OpenAttemptMapper;
import com.minecraftcitiesnetwork.exams.core.storage.SqlSessionWrapper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/**
 * Open attempts in the OpenAttempt table, written on the IO thread. That thread runs one task at a
 * time in order, so a delete is never overtaken by the save before it.
 *
 * <p>A save that fails is warned about and the attempt carries on: it then does not survive a restart.
 * A delete that fails is tried again until it works, and once more on a stop: a row left behind
 * would bring back an attempt that has ended, to be refunded or rewarded twice.
 */
public final class SqlSavedAttempts implements SavedAttempts {

    private final ExamsDatabase database;
    private final Executor io;
    private final Executor retry;
    private final Consumer<String> warn;
    /** Players whose ended attempt is still in the table. IO thread only. */
    private final Set<UUID> undeleted = new HashSet<>();

    /** @param retry runs a task on the IO thread too, but after a while */
    public SqlSavedAttempts(@NotNull ExamsDatabase database, @NotNull Executor io, @NotNull Executor retry,
                            @NotNull Consumer<String> warn) {
        this.database = database;
        this.io = io;
        this.retry = retry;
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
        this.io.execute(() -> {
            try {
                write(mapper -> mapper.upsert(OpenAttemptEntity.of(attempt)));
                // It has replaced the ended one's row.
                this.undeleted.remove(attempt.playerId());
            } catch (RuntimeException ex) {
                this.warn.accept("Could not save the open attempt at " + attempt.examId() + " by " + attempt.playerId() + " (question "
                        + (attempt.questionIndex() + 1) + "), so a restart would lose it: " + ex.getMessage());
            }
        });
    }

    @Override
    public void delete(@NotNull UUID player) {
        this.io.execute(() -> {
            try {
                write(mapper -> mapper.delete(player));
                this.undeleted.remove(player);
            } catch (RuntimeException ex) {
                this.warn.accept("Could not delete the saved attempt of " + player + ", so it is tried again: " + ex.getMessage());
                if (this.undeleted.isEmpty()) {
                    this.retry.execute(this::deleteAgain);
                }
                this.undeleted.add(player);
            }
        });
    }

    /** The server is stopping: the last try at what could not be deleted. Call it before the IO thread shuts down. */
    public void finish() {
        this.io.execute(() -> {
            deleteLeftOver();
            this.undeleted.forEach(player -> this.warn.accept("The saved attempt of " + player + " has ended but could not be "
                    + "deleted, so it comes back when they next join"));
        });
    }

    private void deleteAgain() {
        deleteLeftOver();
        if (!this.undeleted.isEmpty()) {
            this.retry.execute(this::deleteAgain);
        }
    }

    private void deleteLeftOver() {
        try {
            for (UUID player : List.copyOf(this.undeleted)) {
                write(mapper -> mapper.delete(player));
                this.undeleted.remove(player);
            }
        } catch (RuntimeException ex) {
            // Already warned about. The rest would wait for the same lock, so they are left for the next try.
        }
    }

    private void write(@NotNull Consumer<OpenAttemptMapper> write) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            write.accept(session.openAttemptMapper());
        }
    }
}
