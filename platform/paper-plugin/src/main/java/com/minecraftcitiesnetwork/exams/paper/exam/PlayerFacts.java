package com.minecraftcitiesnetwork.exams.paper.exam;

import java.util.Optional;
import java.util.OptionalInt;
import org.jetbrains.annotations.NotNull;

/** What requirements ask of a player. The Paper side reads them off the online player. */
public interface PlayerFacts {

    boolean hasPermission(@NotNull String node);

    /** @return empty when the server has no untyped statistic by that name */
    @NotNull OptionalInt statistic(@NotNull String statistic);

    /** @return the text with PlaceholderAPI's placeholders filled; empty without PlaceholderAPI */
    @NotNull Optional<String> placeholder(@NotNull String text);
}
