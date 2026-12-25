package com.minecraftcitiesnetwork.exams.paper.block;

import com.minecraftcitiesnetwork.exams.api.event.ExamBlockCreateEvent;
import com.minecraftcitiesnetwork.exams.api.event.ExamBlockRemoveEvent;
import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import java.util.UUID;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Fires the API's exam block events through Bukkit's plugin manager. A player or world gone refuses. */
public final class BukkitExamBlockEvents implements ExamBlockEvents {

    private final Server server;

    public BukkitExamBlockEvents(@NotNull Server server) {
        this.server = server;
    }

    @Override
    public boolean allowCreate(@NotNull ExamBlockPosition position, @NotNull UUID player, @NotNull String examId) {
        Block block = block(position);
        Player online = this.server.getPlayer(player);
        return block != null && online != null && new ExamBlockCreateEvent(block, online, examId).callEvent();
    }

    @Override
    public boolean allowRemove(@NotNull ExamBlockPosition position, @NotNull UUID player, @NotNull String examId) {
        Block block = block(position);
        Player online = this.server.getPlayer(player);
        return block != null && online != null && new ExamBlockRemoveEvent(block, online, examId).callEvent();
    }

    private @Nullable Block block(@NotNull ExamBlockPosition position) {
        World world = this.server.getWorld(position.worldUuid());
        return world == null ? null : world.getBlockAt(position.x(), position.y(), position.z());
    }
}
