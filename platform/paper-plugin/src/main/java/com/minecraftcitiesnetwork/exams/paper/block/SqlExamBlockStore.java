package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.SqlSessionWrapper;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/** Exam blocks in the ExamBlock table. */
public final class SqlExamBlockStore implements ExamBlockStore {

    private final ExamsDatabase database;

    public SqlExamBlockStore(@NotNull ExamsDatabase database) {
        this.database = database;
    }

    @Override
    public @NotNull List<ExamBlockEntity> all() {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            return session.blockMapper().selectAll();
        }
    }

    @Override
    public void insert(@NotNull ExamBlockEntity examBlock) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            session.blockMapper().insert(examBlock);
        }
    }

    @Override
    public int insertMissing(@NotNull List<ExamBlockEntity> examBlocks) {
        try (SqlSessionWrapper session = this.database.openSession(false)) {
            Set<ExamBlockPosition> taken = new HashSet<>();
            for (ExamBlockEntity existing : session.blockMapper().selectAll()) {
                taken.add(existing.position());
            }
            int inserted = 0;
            for (ExamBlockEntity examBlock : examBlocks) {
                if (taken.add(examBlock.position())) {
                    session.blockMapper().insert(examBlock);
                    inserted++;
                }
            }
            session.commit();
            return inserted;
        }
    }

    @Override
    public boolean delete(@NotNull ExamBlockPosition position) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            return session.blockMapper().delete(position.worldUuid(), position.x(), position.y(), position.z()) > 0;
        }
    }
}
