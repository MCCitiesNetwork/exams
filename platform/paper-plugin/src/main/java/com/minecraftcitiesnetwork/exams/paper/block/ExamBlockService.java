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
 * memory never claims what the database lacks. Results complete on the main thread; a refusal
 * completes at once, before anything changes. Call on the main thread.
 */
public final class ExamBlockService {

    public sealed interface CreateResult {
        record Created() implements CreateResult {
        }

        record AlreadyExists() implements CreateResult {
        }

        /** A listener cancelled {@code ExamBlockCreateEvent}. */
        record Cancelled() implements CreateResult {
        }

        record Failed(@NotNull Throwable cause) implements CreateResult {
        }
    }

    public sealed interface RemoveResult {
        record Removed() implements RemoveResult {
        }

        record NotAnExamBlock() implements RemoveResult {
        }

        /** A listener cancelled {@code ExamBlockRemoveEvent}. */
        record Cancelled() implements RemoveResult {
        }

        record Failed(@NotNull Throwable cause) implements RemoveResult {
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

    public @NotNull CompletableFuture<CreateResult> create(@NotNull ExamBlockPosition position, @NotNull UUID player,
                                                           @NotNull String examId) {
        if (this.index.containsKey(position)) {
            return CompletableFuture.completedFuture(new CreateResult.AlreadyExists());
        }
        if (!this.events.allowCreate(position, player, examId)) {
            return CompletableFuture.completedFuture(new CreateResult.Cancelled());
        }
        this.index.put(position, examId);
        ExamBlockEntity row = new ExamBlockEntity(position.worldUuid(), position.x(), position.y(), position.z(),
                examId, this.clock.get());
        return CompletableFuture.runAsync(() -> this.store.insert(row), this.io)
                .handleAsync((ignored, failure) -> {
                    if (failure == null) {
                        return (CreateResult) new CreateResult.Created();
                    }
                    this.index.remove(position, examId);
                    return new CreateResult.Failed(failure);
                }, this.mainThread);
    }

    public @NotNull CompletableFuture<RemoveResult> remove(@NotNull ExamBlockPosition position, @NotNull UUID player) {
        String examId = this.index.get(position);
        if (examId == null) {
            return CompletableFuture.completedFuture(new RemoveResult.NotAnExamBlock());
        }
        if (!this.events.allowRemove(position, player, examId)) {
            return CompletableFuture.completedFuture(new RemoveResult.Cancelled());
        }
        this.index.remove(position);
        return CompletableFuture.runAsync(() -> this.store.delete(position), this.io)
                .handleAsync((ignored, failure) -> {
                    if (failure == null) {
                        return (RemoveResult) new RemoveResult.Removed();
                    }
                    this.index.putIfAbsent(position, examId);
                    return new RemoveResult.Failed(failure);
                }, this.mainThread);
    }
}
