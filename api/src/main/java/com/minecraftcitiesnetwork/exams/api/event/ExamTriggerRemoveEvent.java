package com.minecraftcitiesnetwork.exams.api.event;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired before an exam block is removed, by command or by breaking it. Cancelling it keeps the block. */
public final class ExamTriggerRemoveEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Block block;
    private final Player player;
    private final String examId;
    private boolean cancelled;

    public ExamTriggerRemoveEvent(@NotNull Block block, @NotNull Player player, @NotNull String examId) {
        this.block = block;
        this.player = player;
        this.examId = examId;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }

    public @NotNull Block block() {
        return this.block;
    }

    public @NotNull Player player() {
        return this.player;
    }

    /** The exam the block starts. */
    public @NotNull String examId() {
        return this.examId;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }
}
