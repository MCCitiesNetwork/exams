package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockEntity;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Where exam blocks are kept. Every method blocks: call it off the main thread. Failures throw. */
public interface ExamBlockStore {

    @NotNull List<ExamBlockEntity> all();

    /** Fails when the position already has a block. */
    void insert(@NotNull ExamBlockEntity examBlock);

    /** Inserts, in one transaction, every exam block whose position has none yet. @return how many were inserted */
    int insertMissing(@NotNull List<ExamBlockEntity> examBlocks);

    /** @return false when there was no block there */
    boolean delete(@NotNull ExamBlockPosition position);
}
