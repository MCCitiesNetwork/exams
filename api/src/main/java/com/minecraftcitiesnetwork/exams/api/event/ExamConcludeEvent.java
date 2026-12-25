package com.minecraftcitiesnetwork.exams.api.event;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired once whenever an attempt ends, whatever its {@link #outcome()}: the last question answered,
 * the time limit run out, cancelled, or abandoned. A pass fires it before rewards are granted.
 * Always on the main thread.
 *
 * <p>A server stop does not end an attempt: it is saved and carries on when its player is next back.
 * If its exam changed or was removed meanwhile, it ends then as {@link AttemptOutcome#EXAM_CHANGED}.
 */
public final class ExamConcludeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final ExamAttempt attempt;
    private final OfflinePlayer player;
    private final AttemptOutcome outcome;

    public ExamConcludeEvent(@NotNull ExamAttempt attempt, @NotNull OfflinePlayer player, @NotNull AttemptOutcome outcome) {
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

    /**
     * The player who took the exam. They may be offline: an attempt kept through the disconnect
     * grace time can time out or be abandoned while they are away. {@link OfflinePlayer#getPlayer()}
     * gives them when online.
     */
    public @NotNull OfflinePlayer player() {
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
