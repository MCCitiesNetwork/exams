package com.minecraftcitiesnetwork.exams.api.event;

import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired after the fee is paid and before the first question is shown. Cancelling it refunds the
 * fee and the attempt never starts. Fired once per attempt: not again when an attempt carries on
 * after a restart.
 */
public final class ExamCommenceEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final ExamAttempt attempt;
    private final Player player;
    private boolean cancelled;

    public ExamCommenceEvent(@NotNull ExamAttempt attempt, @NotNull Player player) {
        this.attempt = attempt;
        this.player = player;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }

    public @NotNull ExamAttempt attempt() {
        return this.attempt;
    }

    public @NotNull Player player() {
        return this.player;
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
