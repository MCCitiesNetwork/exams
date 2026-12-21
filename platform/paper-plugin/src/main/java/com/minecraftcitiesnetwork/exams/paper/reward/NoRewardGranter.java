package com.minecraftcitiesnetwork.exams.paper.reward;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Without LuckPerms, nothing can be granted; pass commands still run. */
public final class NoRewardGranter implements RewardGranter {

    @Override
    public @NotNull CompletableFuture<Void> grant(@NotNull UUID player, @NotNull RewardPlan plan) {
        return CompletableFuture.completedFuture(null);
    }
}
