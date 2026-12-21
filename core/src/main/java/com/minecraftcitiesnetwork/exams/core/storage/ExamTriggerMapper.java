package com.minecraftcitiesnetwork.exams.core.storage;

import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Vendor-neutral contract. The SQL lives on the vendor sub-interface. */
public interface ExamTriggerMapper {

    int insert(@NotNull ExamTriggerEntity trigger);

    /** Every exam block on the server; they are few, and all are kept in memory. */
    @NotNull List<ExamTriggerEntity> selectAll();

    /** @return the number of rows deleted: 0 means there was no exam block there */
    int delete(@NotNull UUID worldUuid, int x, int y, int z);
}
