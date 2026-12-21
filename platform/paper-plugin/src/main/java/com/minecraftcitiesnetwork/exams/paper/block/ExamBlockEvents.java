package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** Asks other plugins whether an exam block may be made or removed. Called on the main thread. */
public interface ExamBlockEvents {

    /** @return false when a listener cancelled it */
    boolean allowCreate(@NotNull ExamBlockPosition position, @NotNull UUID player, @NotNull String examId);

    /** @return false when a listener cancelled it */
    boolean allowRemove(@NotNull ExamBlockPosition position, @NotNull UUID player, @NotNull String examId);
}
