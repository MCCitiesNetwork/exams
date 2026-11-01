package com.minecraftcitiesnetwork.exams.hook.event;

import com.minecraftcitiesnetwork.exams.hook.event.base.ExamTriggerEvent;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when an exam trigger block is removed.
 */
public final class ExamTriggerRemoveEvent extends ExamTriggerEvent {

    public ExamTriggerRemoveEvent(@NotNull final Block block, @NotNull final Player player) {
        super(block, player);
    }
}

