package com.minecraftcitiesnetwork.exams.paper.economy;

import com.minecraftcitiesnetwork.exams.paper.UnfinishedWork;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * Runs an economy call on the thread its provider needs: the payments executor for Treasury, which
 * does database IO, and inline for Vault, whose providers expect the main thread. Called from the main
 * thread; the future completes on it.
 */
public final class EconomyCalls {

    private final Executor payments;
    private final UnfinishedWork unfinished;

    public EconomyCalls(@NotNull Executor payments, @NotNull UnfinishedWork unfinished) {
        this.payments = payments;
        this.unfinished = unfinished;
    }

    /** @param what names the call in the log, should the server stop before it is done */
    public <T> @NotNull CompletableFuture<T> run(@NotNull EconomyProvider provider, @NotNull String what,
                                                 @NotNull Supplier<T> call) {
        if (!provider.blocking()) {
            try {
                return CompletableFuture.completedFuture(call.get());
            } catch (RuntimeException | LinkageError ex) {
                // A LinkageError is an economy plugin built against another version of Vault.
                return CompletableFuture.failedFuture(ex);
            }
        }
        return this.unfinished.track(what, CompletableFuture.supplyAsync(call, this.payments));
    }
}
