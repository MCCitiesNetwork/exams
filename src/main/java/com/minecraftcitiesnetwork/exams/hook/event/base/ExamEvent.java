package com.minecraftcitiesnetwork.exams.hook.event.base;

import com.minecraftcitiesnetwork.exams.data.Exam;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public class ExamEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();


    @NotNull
    private final Exam exam;
    @NotNull
    private final Player player;


    @Contract(pure = true)
    protected ExamEvent(@NotNull final Exam exam, @NotNull final Player player) {
        this.exam = exam;
        this.player = player;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    @NotNull
    @Contract(pure = true)
    public final Exam getExam() {
        return this.exam;
    }

    @NotNull
    @Contract(pure = true)
    public final Player getPlayer() {
        return this.player;
    }

    @NotNull
    @Override
    public final HandlerList getHandlers() {
        return HANDLERS;
    }

}
