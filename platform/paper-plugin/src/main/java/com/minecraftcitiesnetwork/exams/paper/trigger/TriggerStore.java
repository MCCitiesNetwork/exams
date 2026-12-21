package com.minecraftcitiesnetwork.exams.paper.trigger;

import com.minecraftcitiesnetwork.exams.core.storage.ExamTriggerEntity;
import com.minecraftcitiesnetwork.exams.core.storage.TriggerPosition;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Where exam blocks are kept. Every method blocks: call it off the main thread. Failures throw. */
public interface TriggerStore {

    @NotNull List<ExamTriggerEntity> all();

    /** Fails when the position already has a block. */
    void insert(@NotNull ExamTriggerEntity trigger);

    /** Inserts, in one transaction, every trigger whose position has none yet. @return how many were inserted */
    int insertMissing(@NotNull List<ExamTriggerEntity> triggers);

    /** @return false when there was no block there */
    boolean delete(@NotNull TriggerPosition position);
}
