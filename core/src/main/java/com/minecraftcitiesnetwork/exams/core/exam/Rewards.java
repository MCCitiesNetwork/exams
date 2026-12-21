package com.minecraftcitiesnetwork.exams.core.exam;

import java.util.List;
import org.jetbrains.annotations.NotNull;

/** What passing grants, through LuckPerms. {@code exams.exam.<id>} is granted on top of these. */
public record Rewards(@NotNull List<String> addGroups, @NotNull List<String> removeGroups,
                      @NotNull List<String> clearTracks, @NotNull List<String> permissions) {

    public static final Rewards EMPTY = new Rewards(List.of(), List.of(), List.of(), List.of());

    public Rewards {
        addGroups = List.copyOf(addGroups);
        removeGroups = List.copyOf(removeGroups);
        clearTracks = List.copyOf(clearTracks);
        permissions = List.copyOf(permissions);
    }

    public boolean isEmpty() {
        return addGroups.isEmpty() && removeGroups.isEmpty() && clearTracks.isEmpty() && permissions.isEmpty();
    }
}
