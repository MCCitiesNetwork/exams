package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.api.event.ExamCommenceEvent;
import com.minecraftcitiesnetwork.exams.api.event.ExamConcludeEvent;
import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Fires the API's events through Bukkit's plugin manager. */
public final class BukkitExamEvents implements ExamEvents {

    private final Server server;

    public BukkitExamEvents(@NotNull Server server) {
        this.server = server;
    }

    @Override
    public boolean commence(@NotNull Attempt attempt) {
        Player player = this.server.getPlayer(attempt.playerId());
        if (player == null) {
            return false;
        }
        ExamCommenceEvent event = new ExamCommenceEvent(attempt, player);
        this.server.getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    @Override
    public void conclude(@NotNull Attempt attempt, @NotNull AttemptOutcome outcome) {
        Player player = this.server.getPlayer(attempt.playerId());
        if (player != null) {
            this.server.getPluginManager().callEvent(new ExamConcludeEvent(attempt, player, outcome));
        }
    }
}
