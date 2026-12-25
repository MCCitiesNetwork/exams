package com.minecraftcitiesnetwork.exams.paper.reward;

import com.minecraftcitiesnetwork.exams.core.exam.Rewards;
import com.minecraftcitiesnetwork.exams.core.history.ExamPasses;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * What a pass changes, worked out before anything is touched. LuckPerms stores group names in
 * lower case, so they are lowered here. A granter removes before it adds, so a group both removed
 * and added ends up added.
 */
public record RewardPlan(@NotNull List<String> addGroups, @NotNull List<String> removeGroups,
                         @NotNull List<String> clearTracks, @NotNull List<String> permissions) {

    public static @NotNull RewardPlan of(@NotNull String examId, @NotNull Rewards rewards) {
        Set<String> add = lowered(rewards.addGroups());
        Set<String> remove = lowered(rewards.removeGroups());
        Set<String> permissions = new LinkedHashSet<>(rewards.permissions());
        permissions.add(ExamPasses.node(examId));
        return new RewardPlan(List.copyOf(add), List.copyOf(remove), List.copyOf(new LinkedHashSet<>(rewards.clearTracks())),
                List.copyOf(permissions));
    }

    private static @NotNull Set<String> lowered(@NotNull List<String> groups) {
        Set<String> lowered = new LinkedHashSet<>();
        for (String group : groups) {
            lowered.add(group.toLowerCase(Locale.ROOT));
        }
        return lowered;
    }
}
