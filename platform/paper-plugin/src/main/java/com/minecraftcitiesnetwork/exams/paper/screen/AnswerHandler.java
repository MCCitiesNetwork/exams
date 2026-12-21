package com.minecraftcitiesnetwork.exams.paper.screen;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Takes an answer from a dialog, form or command. Called on the main thread. */
public interface AnswerHandler {

    /**
     * @param questionIndex the question the screen showed, so an answer from a screen that outlived
     *                      its question is not counted for a later one
     * @param answerIndex   the answer as shown, before any shuffle is undone
     */
    void answer(@NotNull Player player, int questionIndex, int answerIndex);
}
