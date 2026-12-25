package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

final class MemoryAttemptStore implements AttemptStore {

    final List<AttemptRecord> rows = new ArrayList<>();
    boolean failWrites;
    boolean failReads;

    @Override
    public synchronized @NotNull List<AttemptRecord> byPlayer(@NotNull UUID player, int limit) {
        if (this.failReads) {
            throw new IllegalStateException("database is down");
        }
        return this.rows.stream()
                .filter(row -> row.player().equals(player))
                .sorted(Comparator.comparing(AttemptRecord::finished).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public synchronized @NotNull PlayerRecord recordOf(@NotNull UUID player) {
        if (this.failReads) {
            throw new IllegalStateException("database is down");
        }
        return PlayerRecord.of(this.rows.stream().filter(row -> row.player().equals(player)).toList());
    }

    @Override
    public synchronized void insert(@NotNull AttemptRecord attempt) {
        if (this.failWrites) {
            throw new IllegalStateException("database is down");
        }
        this.rows.add(attempt);
    }
}
