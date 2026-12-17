package com.minecraftcitiesnetwork.exams.data.predicate;

import net.kyori.adventure.text.Component;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Stands in for a predicate whose YAML could not be read. It always fails, so a typo in one
 * requirement blocks that exam from starting instead of silently removing the requirement.
 */
final class InvalidPredicate implements ExamPredicate {

    private static final Component MESSAGE =
            Component.text("This exam is misconfigured. Please contact an administrator.");

    private final String path;

    InvalidPredicate(@NotNull String path) {
        this.path = path;
    }

    @Override
    public boolean test(@NotNull Player player) {
        return false;
    }

    @Override
    public @NotNull Component errorMessage() {
        return MESSAGE;
    }

    @Override
    public @NotNull Component errorMessage(@NotNull Player player) {
        return MESSAGE;
    }

    @Override
    public void saveTo(@NotNull ConfigurationSection section) {
        // Nothing to save. Rewriting a predicates section would drop the invalid entry, so avoid saving while one exists.
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof InvalidPredicate other && this.path.equals(other.path);
    }

    @Override
    public int hashCode() {
        return this.path.hashCode();
    }

}
