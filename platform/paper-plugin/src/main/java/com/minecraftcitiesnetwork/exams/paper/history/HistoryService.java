package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/**
 * Each online player's exam record, loaded on join and dropped on quit, so the exam flow and
 * placeholders never wait on the database. A finished attempt updates memory at once and is
 * written on the IO executor.
 *
 * <p>Call {@link #load}, {@link #loadIfMissing}, {@link #record} and {@link #forget} on the main thread. The IO executor
 * must run tasks one at a time, in order: an attempt recorded while a load is running is then
 * missing from what the load read, and is added when the load completes.
 */
public final class HistoryService {

    /** Read from any thread: PlaceholderAPI may ask from async chat. */
    private final Map<UUID, PlayerRecord> records = new ConcurrentHashMap<>();
    /** Players whose load is running, with what was recorded meanwhile. Main thread only. */
    private final Map<UUID, List<AttemptRecord>> loading = new HashMap<>();
    private final AttemptStore store;
    private final Executor io;
    private final Executor mainThread;
    private final Consumer<String> warn;

    public HistoryService(@NotNull AttemptStore store, @NotNull Executor io, @NotNull Executor mainThread,
                          @NotNull Consumer<String> warn) {
        this.store = store;
        this.io = io;
        this.mainThread = mainThread;
        this.warn = warn;
    }

    public void load(@NotNull UUID player) {
        List<AttemptRecord> recordedMeanwhile = new ArrayList<>();
        this.loading.put(player, recordedMeanwhile);
        CompletableFuture.supplyAsync(() -> this.store.recordOf(player), this.io)
                .whenCompleteAsync((stored, failure) -> {
                    // A forget, or a newer load, since this one started makes its result stale.
                    if (this.loading.get(player) != recordedMeanwhile) {
                        return;
                    }
                    this.loading.remove(player);
                    if (failure != null) {
                        this.warn.accept("Could not load the exam records of " + player + ": " + failure.getMessage());
                        return;
                    }
                    PlayerRecord record = stored;
                    for (AttemptRecord attempt : recordedMeanwhile) {
                        record = record.with(attempt);
                    }
                    this.records.put(player, record);
                }, this.mainThread);
    }

    /** Loads the player's record unless it is there or on its way: a load that failed is tried again. */
    public void loadIfMissing(@NotNull UUID player) {
        if (!this.records.containsKey(player) && !this.loading.containsKey(player)) {
            load(player);
        }
    }

    /** @return empty until the player's record has loaded */
    public @NotNull Optional<PlayerRecord> recordOf(@NotNull UUID player) {
        return Optional.ofNullable(this.records.get(player));
    }

    public void forget(@NotNull UUID player) {
        this.loading.remove(player);
        this.records.remove(player);
    }

    /** Adds a finished attempt to the player's record, if loaded, and writes it. */
    public void record(@NotNull AttemptRecord attempt) {
        List<AttemptRecord> recordedMeanwhile = this.loading.get(attempt.player());
        if (recordedMeanwhile != null) {
            recordedMeanwhile.add(attempt);
        }
        this.records.computeIfPresent(attempt.player(), (player, record) -> record.with(attempt));
        CompletableFuture.runAsync(() -> this.store.insert(attempt), this.io)
                .exceptionally(failure -> {
                    this.warn.accept("Could not save an attempt at " + attempt.examId() + " by " + attempt.player()
                            + " (" + attempt.outcome() + ", " + attempt.percent() + "%): " + failure.getMessage());
                    return null;
                });
    }

    /** The player's latest attempts, newest first, online or not. Completes on the main thread. */
    public @NotNull CompletableFuture<List<AttemptRecord>> recent(@NotNull UUID player, int limit) {
        return CompletableFuture.supplyAsync(() -> this.store.byPlayer(player, limit), this.io)
                .thenApplyAsync(attempts -> attempts, this.mainThread);
    }
}
