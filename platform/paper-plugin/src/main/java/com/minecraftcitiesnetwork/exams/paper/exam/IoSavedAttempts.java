package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/**
 * Saves on the IO thread. That thread runs one task at a time in order, so a delete is never
 * overtaken by the save before it. A failure is warned about and the attempt carries on: it then
 * does not survive a restart.
 */
public final class IoSavedAttempts implements SavedAttempts {

    private final OpenAttemptStore store;
    private final Executor io;
    private final Consumer<String> warn;

    public IoSavedAttempts(@NotNull OpenAttemptStore store, @NotNull Executor io, @NotNull Consumer<String> warn) {
        this.store = store;
        this.io = io;
        this.warn = warn;
    }

    @Override
    public void save(@NotNull SavedAttempt attempt) {
        CompletableFuture.runAsync(() -> this.store.save(attempt), this.io).exceptionally(failure -> {
            this.warn.accept("Could not save the open attempt at " + attempt.examId() + " by " + attempt.playerId()
                    + " (question " + (attempt.questionIndex() + 1) + "), so a restart would lose it: " + failure.getMessage());
            return null;
        });
    }

    @Override
    public void delete(@NotNull UUID player) {
        CompletableFuture.runAsync(() -> this.store.delete(player), this.io).exceptionally(failure -> {
            this.warn.accept("Could not delete the saved attempt of " + player
                    + ", so it may come back after a restart: " + failure.getMessage());
            return null;
        });
    }
}
