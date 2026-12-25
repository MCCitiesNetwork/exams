package com.minecraftcitiesnetwork.exams.paper.reward;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Applies a pass's rewards to a player. The future may complete on any thread. */
public interface RewardGranter {

    @NotNull CompletableFuture<Void> grant(@NotNull UUID player, @NotNull RewardPlan plan);
}
