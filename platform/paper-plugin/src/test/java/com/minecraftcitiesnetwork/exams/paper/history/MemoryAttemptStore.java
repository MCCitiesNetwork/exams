package com.minecraftcitiesnetwork.exams.paper.history;

import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

final class MemoryAttemptStore implements AttemptStore {

    final List<AttemptRecord> rows = new ArrayList<>();
    boolean failWrites;

    @Override
    public synchronized @NotNull List<AttemptRecord> byPlayer(@NotNull UUID player, int limit) {
        return this.rows.stream()
                .filter(row -> row.player().equals(player))
                .sorted(Comparator.comparing(AttemptRecord::finished).reversed())
                .limit(limit < 0 ? Long.MAX_VALUE : limit)
                .toList();
    }

    @Override
    public synchronized void insert(@NotNull AttemptRecord attempt) {
        if (this.failWrites) {
            throw new IllegalStateException("database is down");
        }
        this.rows.add(attempt);
    }
}
