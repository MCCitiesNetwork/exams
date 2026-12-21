package com.minecraftcitiesnetwork.exams.paper.economy;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * Runs an economy call on the thread its provider needs: the IO executor for Treasury, which does
 * database IO, and inline for Vault, whose providers expect the main thread. Called from the main
 * thread; the future completes on it.
 */
public final class EconomyCalls {

    private final Executor io;
    private final Executor mainThread;

    public EconomyCalls(@NotNull Executor io, @NotNull Executor mainThread) {
        this.io = io;
        this.mainThread = mainThread;
    }

    public <T> @NotNull CompletableFuture<T> run(@NotNull EconomyProvider provider, @NotNull Supplier<T> call) {
        if (!provider.blocking()) {
            try {
                return CompletableFuture.completedFuture(call.get());
            } catch (RuntimeException ex) {
                return CompletableFuture.failedFuture(ex);
            }
        }
        return CompletableFuture.supplyAsync(call, this.io).thenApplyAsync(Function.identity(), this.mainThread);
    }
}
