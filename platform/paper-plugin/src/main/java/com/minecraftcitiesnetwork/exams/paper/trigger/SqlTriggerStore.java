package com.minecraftcitiesnetwork.exams.paper.trigger;

import com.minecraftcitiesnetwork.exams.core.storage.ExamTriggerEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamsDatabase;
import com.minecraftcitiesnetwork.exams.core.storage.SqlSessionWrapper;
import com.minecraftcitiesnetwork.exams.core.storage.TriggerPosition;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/** Exam blocks in the ExamTrigger table. */
public final class SqlTriggerStore implements TriggerStore {

    private final ExamsDatabase database;

    public SqlTriggerStore(@NotNull ExamsDatabase database) {
        this.database = database;
    }

    @Override
    public @NotNull List<ExamTriggerEntity> all() {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            return session.triggerMapper().selectAll();
        }
    }

    @Override
    public void insert(@NotNull ExamTriggerEntity trigger) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            session.triggerMapper().insert(trigger);
        }
    }

    @Override
    public int insertMissing(@NotNull List<ExamTriggerEntity> triggers) {
        try (SqlSessionWrapper session = this.database.openSession(false)) {
            Set<TriggerPosition> taken = new HashSet<>();
            for (ExamTriggerEntity existing : session.triggerMapper().selectAll()) {
                taken.add(existing.position());
            }
            int inserted = 0;
            for (ExamTriggerEntity trigger : triggers) {
                if (taken.add(trigger.position())) {
                    session.triggerMapper().insert(trigger);
                    inserted++;
                }
            }
            session.commit();
            return inserted;
        }
    }

    @Override
    public boolean delete(@NotNull TriggerPosition position) {
        try (SqlSessionWrapper session = this.database.openSession(true)) {
            return session.triggerMapper().delete(position.worldUuid(), position.x(), position.y(), position.z()) > 0;
        }
    }
}
