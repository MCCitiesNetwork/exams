package com.minecraftcitiesnetwork.exams.paper.reward;

import com.minecraftcitiesnetwork.exams.core.exam.Rewards;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * What a pass changes, worked out before anything is touched. LuckPerms stores group names in
 * lower case, so they are lowered here. Removals happen first, so a group both removed and added
 * ends up added; it is dropped from the removals so the result does not depend on that order.
 */
public record RewardPlan(@NotNull List<String> addGroups, @NotNull List<String> removeGroups,
                         @NotNull List<String> clearTracks, @NotNull List<String> permissions) {

    public static final String EXAM_NODE_PREFIX = "exams.exam.";

    public static @NotNull RewardPlan of(@NotNull String examId, @NotNull Rewards rewards) {
        Set<String> add = lowered(rewards.addGroups());
        Set<String> remove = lowered(rewards.removeGroups());
        remove.removeAll(add);
        Set<String> permissions = new LinkedHashSet<>(rewards.permissions());
        permissions.add(examNode(examId));
        return new RewardPlan(List.copyOf(add), List.copyOf(remove), List.copyOf(new LinkedHashSet<>(rewards.clearTracks())),
                List.copyOf(permissions));
    }

    /** The node a pass grants, which also counts as a pass for prerequisites and placeholders. */
    public static @NotNull String examNode(@NotNull String examId) {
        return EXAM_NODE_PREFIX + examId;
    }

    private static @NotNull Set<String> lowered(@NotNull List<String> groups) {
        Set<String> lowered = new LinkedHashSet<>();
        for (String group : groups) {
            lowered.add(group.toLowerCase(Locale.ROOT));
        }
        return lowered;
    }
}
