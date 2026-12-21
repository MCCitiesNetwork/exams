package com.minecraftcitiesnetwork.exams.api.event;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when a player finishes the last question or the time limit runs out, before rewards are
 * granted. It is not fired for cancelled or abandoned attempts.
 */
public final class ExamConcludeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final ExamAttempt attempt;
    private final Player player;
    private final AttemptOutcome outcome;

    public ExamConcludeEvent(@NotNull ExamAttempt attempt, @NotNull Player player, @NotNull AttemptOutcome outcome) {
        this.attempt = attempt;
        this.player = player;
        this.outcome = outcome;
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

    public @NotNull AttemptOutcome outcome() {
        return this.outcome;
    }

    public boolean passed() {
        return this.outcome == AttemptOutcome.PASSED;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }
}
