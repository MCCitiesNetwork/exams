package com.minecraftcitiesnetwork.exams.paper.screen;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Turns a click on a dialog's answer button into an answer. */
public final class DialogClickListener implements Listener {

    private final AnswerHandler answers;

    public DialogClickListener(@NotNull AnswerHandler answers) {
        this.answers = answers;
    }

    @EventHandler
    public void onClick(@NotNull PlayerCustomClickEvent event) {
        if (event.getCommonConnection() instanceof PlayerGameConnection connection) {
            DialogClickKeys.parseAnswer(event.getIdentifier())
                    .ifPresent(click -> this.answers.answer(connection.getPlayer().getUniqueId(), click.questionIndex(), click.answerIndex()));
        }
    }
}
