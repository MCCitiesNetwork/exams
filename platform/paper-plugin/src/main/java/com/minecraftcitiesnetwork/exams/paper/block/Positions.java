package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

/** A block's position without the Bukkit types. */
public final class Positions {

    private Positions() {
    }

    public static @NotNull ExamBlockPosition of(@NotNull Block block) {
        return new ExamBlockPosition(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }
}
