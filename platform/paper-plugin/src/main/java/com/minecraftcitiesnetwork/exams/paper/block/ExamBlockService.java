package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * Which blocks start which exam. Lookups are from memory, since every block click asks. Changes
 * take effect in memory at once and are written on the IO executor; a failed write is undone, so
 * memory never claims what the database lacks; the write's future completes on the main thread.
 * Call on the main thread.
 */
public final class ExamBlockService {

    /** What {@link #create} decided, at once. */
    public sealed interface CreateResult {
        /** In memory now; {@code stored} completes when written, or fails after taking the block back out. */
        record Created(@NotNull CompletableFuture<Void> stored) implements CreateResult {
        }

        record AlreadyExists() implements CreateResult {
        }

        /** A listener cancelled {@code ExamBlockCreateEvent}. */
        record Cancelled() implements CreateResult {
        }
    }

    /** What {@link #remove} decided, at once. */
    public sealed interface RemoveResult {
        /** Gone from memory now; {@code deleted} completes when deleted, or fails after putting the block back. */
        record Removed(@NotNull CompletableFuture<Void> deleted) implements RemoveResult {
        }

        record NotAnExamBlock() implements RemoveResult {
        }

        /** A listener cancelled {@code ExamBlockRemoveEvent}. */
        record Cancelled() implements RemoveResult {
        }
    }

    private final Map<ExamBlockPosition, String> index = new ConcurrentHashMap<>();
    private final ExamBlockStore store;
    private final ExamBlockEvents events;
    private final Executor io;
    private final Executor mainThread;
    private final Supplier<Instant> clock;

    public ExamBlockService(@NotNull ExamBlockStore store, @NotNull ExamBlockEvents events, @NotNull Executor io,
                            @NotNull Executor mainThread, @NotNull Supplier<Instant> clock) {
        this.store = store;
        this.events = events;
        this.io = io;
        this.mainThread = mainThread;
        this.clock = clock;
    }

    /** Replaces the index with what is stored. Blocks: call it off the main thread. */
    public void load() {
        Map<ExamBlockPosition, String> loaded = new ConcurrentHashMap<>();
        for (ExamBlockEntity examBlock : this.store.all()) {
            loaded.put(examBlock.position(), examBlock.examId());
        }
        this.index.clear();
        this.index.putAll(loaded);
    }

    public @NotNull Optional<String> examAt(@NotNull ExamBlockPosition position) {
        return Optional.ofNullable(this.index.get(position));
    }

    public @NotNull CreateResult create(@NotNull ExamBlockPosition position, @NotNull UUID player, @NotNull String examId) {
        if (this.index.containsKey(position)) {
            return new CreateResult.AlreadyExists();
        }
        if (!this.events.allowCreate(position, player, examId)) {
            return new CreateResult.Cancelled();
        }
        this.index.put(position, examId);
        ExamBlockEntity row = new ExamBlockEntity(position.worldUuid(), position.x(), position.y(), position.z(),
                examId, this.clock.get());
        return new CreateResult.Created(write(() -> this.store.insert(row), () -> this.index.remove(position, examId)));
    }

    public @NotNull RemoveResult remove(@NotNull ExamBlockPosition position, @NotNull UUID player) {
        String examId = this.index.get(position);
        if (examId == null) {
            return new RemoveResult.NotAnExamBlock();
        }
        if (!this.events.allowRemove(position, player, examId)) {
            return new RemoveResult.Cancelled();
        }
        this.index.remove(position);
        return new RemoveResult.Removed(write(() -> this.store.delete(position), () -> this.index.putIfAbsent(position, examId)));
    }

    /** Runs {@code write} on the IO executor; on failure, {@code undo} runs on the main thread and the result fails. */
    private @NotNull CompletableFuture<Void> write(@NotNull Runnable write, @NotNull Runnable undo) {
        return CompletableFuture.runAsync(write, this.io)
                .whenCompleteAsync((ignored, failure) -> {
                    if (failure != null) {
                        undo.run();
                    }
                }, this.mainThread);
    }
}
