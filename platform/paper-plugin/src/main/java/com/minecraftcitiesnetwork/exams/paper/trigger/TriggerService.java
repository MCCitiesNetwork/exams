package com.minecraftcitiesnetwork.exams.paper.trigger;

import com.minecraftcitiesnetwork.exams.core.storage.ExamTriggerEntity;
import com.minecraftcitiesnetwork.exams.core.storage.TriggerPosition;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * Which blocks start which exam. Lookups are from memory, since every block click asks. Changes
 * take effect in memory at once and are written on the IO executor; a failed write is undone, so
 * memory never claims what the database lacks. Results complete on the main thread. Firing the
 * create and remove events is the caller's job, before calling here.
 */
public final class TriggerService {

    public sealed interface CreateResult {
        record Created() implements CreateResult {
        }

        record AlreadyExists(@NotNull String examId) implements CreateResult {
        }

        record Failed(@NotNull Throwable cause) implements CreateResult {
        }
    }

    public sealed interface RemoveResult {
        record Removed(@NotNull String examId) implements RemoveResult {
        }

        record NotATrigger() implements RemoveResult {
        }

        record Failed(@NotNull Throwable cause) implements RemoveResult {
        }
    }

    private final Map<TriggerPosition, String> index = new ConcurrentHashMap<>();
    private final TriggerStore store;
    private final Executor io;
    private final Executor mainThread;
    private final Supplier<Instant> clock;

    public TriggerService(@NotNull TriggerStore store, @NotNull Executor io, @NotNull Executor mainThread,
                          @NotNull Supplier<Instant> clock) {
        this.store = store;
        this.io = io;
        this.mainThread = mainThread;
        this.clock = clock;
    }

    /** Replaces the index with what is stored. Blocks: call it off the main thread. */
    public void load() {
        Map<TriggerPosition, String> loaded = new ConcurrentHashMap<>();
        for (ExamTriggerEntity trigger : this.store.all()) {
            loaded.put(trigger.position(), trigger.examId());
        }
        this.index.clear();
        this.index.putAll(loaded);
    }

    public @NotNull Optional<String> examAt(@NotNull TriggerPosition position) {
        return Optional.ofNullable(this.index.get(position));
    }

    public @NotNull CompletableFuture<CreateResult> create(@NotNull TriggerPosition position, @NotNull String examId) {
        String existing = this.index.putIfAbsent(position, examId);
        if (existing != null) {
            return CompletableFuture.completedFuture(new CreateResult.AlreadyExists(existing));
        }
        ExamTriggerEntity row = new ExamTriggerEntity(position.worldUuid(), position.x(), position.y(), position.z(),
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

    public @NotNull CompletableFuture<RemoveResult> remove(@NotNull TriggerPosition position) {
        String examId = this.index.remove(position);
        if (examId == null) {
            return CompletableFuture.completedFuture(new RemoveResult.NotATrigger());
        }
        return CompletableFuture.runAsync(() -> this.store.delete(position), this.io)
                .handleAsync((ignored, failure) -> {
                    if (failure == null) {
                        return (RemoveResult) new RemoveResult.Removed(examId);
                    }
                    this.index.putIfAbsent(position, examId);
                    return new RemoveResult.Failed(failure);
                }, this.mainThread);
    }
}
