package com.minecraftcitiesnetwork.exams.paper.economy;

import com.minecraftcitiesnetwork.exams.paper.UnfinishedWork;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class EconomyCallsTest {

    /** Runs tasks inline and remembers which executor ran each. */
    private static final class Recording implements Executor {
        private final String name;
        private final List<String> log;

        Recording(String name, List<String> log) {
            this.name = name;
            this.log = log;
        }

        @Override
        public void execute(@NotNull Runnable command) {
            this.log.add(this.name);
            command.run();
        }
    }

    private static EconomyProvider provider(boolean blocking) {
        return new EconomyProvider() {
            @Override
            public @NotNull String name() {
                return "test";
            }

            @Override
            public @NotNull EconomyProvider reloaded(@NotNull String ownAccount) {
                return this;
            }

            @Override
            public boolean blocking() {
                return blocking;
            }

            @Override
            public @NotNull PaymentResult charge(@NotNull UUID player, @Nullable String account, double amount,
                                                 @NotNull String memo) {
                return new PaymentResult.Success(account);
            }

            @Override
            public @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount,
                                                 @NotNull String memo) {
                return new PaymentResult.Success(account);
            }
        };
    }

    @Test
    void aBlockingProviderRunsOnThePaymentsExecutorAndAnswersOnTheMainThread() {
        List<String> log = new ArrayList<>();
        EconomyCalls calls = new EconomyCalls(new Recording("payments", log), new UnfinishedWork(new Recording("main", log)));
        CompletableFuture<String> result = calls.run(provider(true), "paying", () -> "paid");
        Assertions.assertEquals("paid", result.join());
        Assertions.assertEquals(List.of("payments", "main"), log);
    }

    @Test
    void aProviderThatDoesNoIoRunsInlineOnTheCaller() {
        List<String> log = new ArrayList<>();
        EconomyCalls calls = new EconomyCalls(new Recording("payments", log), new UnfinishedWork(new Recording("main", log)));
        CompletableFuture<String> result = calls.run(provider(false), "paying", () -> "paid");
        Assertions.assertTrue(result.isDone());
        Assertions.assertEquals("paid", result.join());
        Assertions.assertEquals(List.of(), log);
    }

    @Test
    void aFailingCallCompletesExceptionally() {
        EconomyCalls calls = new EconomyCalls(Runnable::run, new UnfinishedWork(Runnable::run));
        CompletableFuture<String> inline = calls.run(provider(false), "paying", () -> {
            throw new IllegalStateException("broken");
        });
        Assertions.assertTrue(inline.isCompletedExceptionally());
        CompletableFuture<String> mismatched = calls.run(provider(false), "paying", () -> {
            throw new NoSuchMethodError("built against another Vault");
        });
        Assertions.assertTrue(mismatched.isCompletedExceptionally());
        CompletableFuture<String> async = calls.run(provider(true), "paying", () -> {
            throw new IllegalStateException("broken");
        });
        Assertions.assertTrue(async.isCompletedExceptionally());
    }
}
