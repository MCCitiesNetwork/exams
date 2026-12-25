package com.minecraftcitiesnetwork.exams.paper;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class UnfinishedWorkTest {

    private static final Duration LIMIT = Duration.ofSeconds(10);

    /** As the server's is once the plugin is disabled. */
    private final UnfinishedWork stopping = new UnfinishedWork(task -> {
        throw new IllegalPluginAccessException("Plugin attempted to register task while disabled");
    });

    private static CompletableFuture<String> soon(String value) {
        return CompletableFuture.supplyAsync(() -> value, CompletableFuture.delayedExecutor(50, TimeUnit.MILLISECONDS));
    }

    @Test
    void aStopWaitsForTheWorkAndFinishesItOnItsOwnThread() {
        CompletableFuture<Thread> finishedOn = this.stopping.track("paying", soon("paid")).thenApply(paid -> Thread.currentThread());
        Assertions.assertEquals(List.of(), this.stopping.finish(LIMIT));
        Assertions.assertSame(Thread.currentThread(), finishedOn.join());
    }

    @Test
    void aStopAlsoWaitsForWhatTheWorkLeadsTo() {
        CompletableFuture<String> refunded = this.stopping.track("paying", soon("paid"))
                .thenCompose(paid -> this.stopping.track("refunding", soon("refunded")));
        Assertions.assertEquals(List.of(), this.stopping.finish(LIMIT));
        Assertions.assertEquals("refunded", refunded.join());
    }

    @Test
    void workStillRunningAtTheLimitIsNamed() {
        this.stopping.track("paying 50", new CompletableFuture<>());
        Assertions.assertEquals(List.of("paying 50"), this.stopping.finish(Duration.ofMillis(20)));
    }

    @Test
    void aFailureReachesTheCallerAndIsNoLongerWaitedFor() {
        UnfinishedWork running = new UnfinishedWork(Runnable::run);
        CompletableFuture<String> failed = running.track("paying", CompletableFuture.failedFuture(new IllegalStateException("down")));
        Assertions.assertTrue(failed.isCompletedExceptionally());
        Assertions.assertEquals(List.of(), running.finish(Duration.ZERO));
    }
}
