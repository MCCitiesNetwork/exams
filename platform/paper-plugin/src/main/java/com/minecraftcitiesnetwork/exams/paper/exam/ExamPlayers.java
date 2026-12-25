package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import com.minecraftcitiesnetwork.exams.paper.screen.AnswerHandler;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * What the exam flow does to players, by id. The Paper side looks the player up and does nothing
 * for one who is offline. Called on the main thread.
 */
public interface ExamPlayers {

    boolean online(@NotNull UUID player);

    void send(@NotNull UUID player, @NotNull Component message);

    boolean hasPermission(@NotNull UUID player, @NotNull String node);

    /** @return one message per requirement the player does not meet */
    @NotNull List<Component> requirementFailures(@NotNull UUID player, @NotNull List<Requirement> requirements);

    void show(@NotNull UUID player, @NotNull Attempt attempt, @NotNull Instant now, @NotNull AnswerHandler answers);

    void closeScreen(@NotNull UUID player);

    /** Runs each line as the console, with the player's placeholders filled. */
    void runCommands(@NotNull UUID player, @NotNull List<String> commands);
}
