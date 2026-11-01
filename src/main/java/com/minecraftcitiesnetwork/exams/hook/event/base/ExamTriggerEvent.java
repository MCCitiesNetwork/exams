package com.minecraftcitiesnetwork.exams.hook.event.base;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

/**
 * Base event for any exam trigger block interaction.
 */
public class ExamTriggerEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    @NotNull
    private final Block block;
    @NotNull
    private final Player player;
    private boolean cancelled;

    @Contract(pure = true)
    public ExamTriggerEvent(@NotNull final Block block, @NotNull final Player player) {
        this.block = block;
        this.player = player;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    @NotNull
    @Contract(pure = true)
    public final Block getBlock() {
        return block;
    }

    @NotNull
    @Contract(pure = true)
    public final Player getPlayer() {
        return this.player;
    }

    @Contract(pure = true)
    @Override
    public final boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public final void setCancelled(final boolean cancel) {
        this.cancelled = cancel;
    }

    @NotNull
    @Override
    public final HandlerList getHandlers() {
        return HANDLERS;
    }
}

