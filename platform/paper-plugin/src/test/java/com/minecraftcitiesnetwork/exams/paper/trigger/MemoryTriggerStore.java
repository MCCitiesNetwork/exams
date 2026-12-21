package com.minecraftcitiesnetwork.exams.paper.trigger;

import com.minecraftcitiesnetwork.exams.core.storage.ExamTriggerEntity;
import com.minecraftcitiesnetwork.exams.core.storage.TriggerPosition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** A store kept in a map, which can be told to fail its writes. */
final class MemoryTriggerStore implements TriggerStore {

    final Map<TriggerPosition, ExamTriggerEntity> rows = new LinkedHashMap<>();
    boolean failWrites;

    Optional<ExamTriggerEntity> find(TriggerPosition position) {
        return Optional.ofNullable(this.rows.get(position));
    }

    @Override
    public synchronized @NotNull List<ExamTriggerEntity> all() {
        return new ArrayList<>(this.rows.values());
    }

    @Override
    public synchronized void insert(@NotNull ExamTriggerEntity trigger) {
        checkWrites();
        if (this.rows.putIfAbsent(trigger.position(), trigger) != null) {
            throw new IllegalStateException("duplicate position");
        }
    }

    @Override
    public synchronized int insertMissing(@NotNull List<ExamTriggerEntity> triggers) {
        checkWrites();
        int inserted = 0;
        for (ExamTriggerEntity trigger : triggers) {
            if (this.rows.putIfAbsent(trigger.position(), trigger) == null) {
                inserted++;
            }
        }
        return inserted;
    }

    @Override
    public synchronized boolean delete(@NotNull TriggerPosition position) {
        checkWrites();
        return this.rows.remove(position) != null;
    }

    private void checkWrites() {
        if (this.failWrites) {
            throw new IllegalStateException("database is down");
        }
    }
}
