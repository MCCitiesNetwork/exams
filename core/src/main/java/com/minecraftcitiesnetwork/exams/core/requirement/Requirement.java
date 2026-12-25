package com.minecraftcitiesnetwork.exams.core.requirement;

import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * Something a player must meet before starting an exam. Messages are MiniMessage templates from
 * the exam file; the paper module fills their placeholders.
 */
public sealed interface Requirement {

    /** @param all whether every node is needed; otherwise any one of them is enough */
    record PermissionRequirement(@NotNull Set<String> nodes, boolean all, @NotNull String message)
            implements Requirement {

        public PermissionRequirement {
            nodes = Set.copyOf(nodes);
        }
    }

    /** @param statistic a Bukkit statistic name, such as {@code PLAY_ONE_MINUTE} */
    record StatisticRequirement(@NotNull String statistic, @NotNull Comparison comparison, int value,
                                @NotNull String message) implements Requirement {
    }

    record PlaceholderRequirement(@NotNull String placeholder, @NotNull Comparison comparison,
                                  @NotNull String value, @NotNull String message) implements Requirement {
    }

    /**
     * Stands in for a requirement the file got wrong. It always fails, so a typo blocks the exam
     * instead of silently dropping a requirement.
     */
    record InvalidRequirement(@NotNull String path, @NotNull String reason) implements Requirement {
    }
}
