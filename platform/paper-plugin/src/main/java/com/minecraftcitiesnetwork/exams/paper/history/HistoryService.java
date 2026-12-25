package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import com.minecraftcitiesnetwork.exams.paper.FailedWrites;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;

/**
 * Each online player's exam record, loaded on join and dropped on quit, so the exam flow and
 * placeholders never wait on the database. A finished attempt updates memory at once and is
 * written on the IO executor. If that fails it is tried again until it works, and once more on a
 * stop: a lost attempt is a lost pass, or a cooldown escaped. Until then it is added to what is read.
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
    /** Finished attempts not yet in the database. IO thread only. */
    private final FailedWrites<AttemptRecord> unsaved;

    /** @param retry runs a task on the IO thread too, but after a while */
    public HistoryService(@NotNull AttemptStore store, @NotNull Executor io, @NotNull Executor retry,
                          @NotNull Executor mainThread, @NotNull Consumer<String> warn) {
        this.store = store;
        this.io = io;
        this.mainThread = mainThread;
        this.warn = warn;
        this.unsaved = new FailedWrites<>(store::insert, retry);
    }

    public void load(@NotNull UUID player) {
        List<AttemptRecord> recordedMeanwhile = new ArrayList<>();
        this.loading.put(player, recordedMeanwhile);
        CompletableFuture.supplyAsync(() -> stored(player), this.io)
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
        this.io.execute(() -> {
            try {
                this.store.insert(attempt);
            } catch (RuntimeException ex) {
                this.warn.accept("Could not save " + described(attempt) + ", so it is tried again: " + ex.getMessage());
                this.unsaved.add(attempt);
            }
        });
    }

    /** The server is stopping: the last try at what could not be saved. Call it before the IO thread shuts down. */
    public void finish() {
        this.io.execute(() -> {
            this.unsaved.tryNow();
            this.unsaved.left().forEach(attempt -> this.warn.accept("Lost " + described(attempt)
                    + ": it could not be saved before the server stopped"));
        });
    }

    private static @NotNull String described(@NotNull AttemptRecord attempt) {
        return "an attempt at " + attempt.examId() + " by " + attempt.player() + " (" + attempt.outcome() + ", "
                + attempt.percent() + "%)";
    }

    /** IO thread. */
    private @NotNull PlayerRecord stored(@NotNull UUID player) {
        PlayerRecord record = this.store.recordOf(player);
        for (AttemptRecord attempt : unsavedOf(player)) {
            record = record.with(attempt);
        }
        return record;
    }

    private @NotNull List<AttemptRecord> unsavedOf(@NotNull UUID player) {
        return this.unsaved.left().stream().filter(attempt -> attempt.player().equals(player)).toList();
    }

    /** The player's latest attempts, newest first, online or not. Completes on the main thread, also when it fails. */
    public @NotNull CompletableFuture<List<AttemptRecord>> recent(@NotNull UUID player, int limit) {
        return CompletableFuture.supplyAsync(() -> Stream.concat(unsavedOf(player).stream(), this.store.byPlayer(player, limit).stream())
                        .sorted(Comparator.comparing(AttemptRecord::finished).reversed())
                        .limit(limit)
                        .toList(), this.io)
                // Unlike thenApplyAsync, this changes thread for a failure too.
                .whenCompleteAsync((attempts, failure) -> { }, this.mainThread);
    }
}
