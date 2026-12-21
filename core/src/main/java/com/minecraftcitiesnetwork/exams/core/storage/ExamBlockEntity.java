package com.minecraftcitiesnetwork.exams.core.storage;

import java.time.Instant;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** One row of ExamBlock: a block that starts an exam when clicked. */
public record ExamBlockEntity(@NotNull UUID worldUuid, int x, int y, int z, @NotNull String examId,
                                @NotNull Instant createdTime) {

    public @NotNull ExamBlockPosition position() {
        return new ExamBlockPosition(this.worldUuid, this.x, this.y, this.z);
    }
}
