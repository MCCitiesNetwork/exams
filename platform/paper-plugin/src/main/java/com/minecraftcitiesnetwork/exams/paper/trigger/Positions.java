package com.minecraftcitiesnetwork.exams.paper.trigger;

import com.minecraftcitiesnetwork.exams.core.storage.TriggerPosition;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

/** A block's position without the Bukkit types. */
public final class Positions {

    private Positions() {
    }

    public static @NotNull TriggerPosition of(@NotNull Block block) {
        return new TriggerPosition(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }
}
