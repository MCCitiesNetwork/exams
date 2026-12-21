package com.minecraftcitiesnetwork.exams.paper.reward;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/** Without LuckPerms, nothing can be granted; pass commands still run. Warns once. */
public final class NoRewardGranter implements RewardGranter {

    private final Logger logger;
    private boolean warned;

    public NoRewardGranter(@NotNull Logger logger) {
        this.logger = logger;
    }

    @Override
    public @NotNull CompletableFuture<Void> grant(@NotNull UUID player, @NotNull RewardPlan plan) {
        if (!this.warned) {
            this.warned = true;
            this.logger.warning("LuckPerms is not installed, so passing an exam grants no groups or permissions, "
                    + "and passes count only from the attempt history.");
        }
        return CompletableFuture.completedFuture(null);
    }
}
