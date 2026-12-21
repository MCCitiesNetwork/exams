package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** A store kept in a map, which can be told to fail its writes. */
final class MemoryExamBlockStore implements ExamBlockStore {

    final Map<ExamBlockPosition, ExamBlockEntity> rows = new LinkedHashMap<>();
    boolean failWrites;

    Optional<ExamBlockEntity> find(ExamBlockPosition position) {
        return Optional.ofNullable(this.rows.get(position));
    }

    @Override
    public synchronized @NotNull List<ExamBlockEntity> all() {
        return new ArrayList<>(this.rows.values());
    }

    @Override
    public synchronized void insert(@NotNull ExamBlockEntity examBlock) {
        checkWrites();
        if (this.rows.putIfAbsent(examBlock.position(), examBlock) != null) {
            throw new IllegalStateException("duplicate position");
        }
    }

    @Override
    public synchronized int insertMissing(@NotNull List<ExamBlockEntity> examBlocks) {
        checkWrites();
        int inserted = 0;
        for (ExamBlockEntity examBlock : examBlocks) {
            if (this.rows.putIfAbsent(examBlock.position(), examBlock) == null) {
                inserted++;
            }
        }
        return inserted;
    }

    @Override
    public synchronized boolean delete(@NotNull ExamBlockPosition position) {
        checkWrites();
        return this.rows.remove(position) != null;
    }

    private void checkWrites() {
        if (this.failWrites) {
            throw new IllegalStateException("database is down");
        }
    }
}
