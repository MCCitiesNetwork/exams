package com.minecraftcitiesnetwork.exams.paper;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.jetbrains.annotations.NotNull;

/**
 * Work that runs off the main thread and must be finished on it: a payment, then the exam it paid
 * for. The scheduler drops a disabled plugin's tasks, so on a stop {@link #finish} waits for that work
 * and finishes it itself; otherwise money would move with nothing to show for it.
 *
 * <p>Call every method on the main thread.
 */
public final class UnfinishedWork {

    private final Executor mainThread;
    /** What is still to be finished, described for the log, by a key of its own. */
    private final Map<Object, String> open = new LinkedHashMap<>();
    /** Work that is done, each to be finished on the main thread. Filled from any thread. */
    private final BlockingQueue<Runnable> done = new LinkedBlockingQueue<>();

    public UnfinishedWork(@NotNull Executor mainThread) {
        this.mainThread = mainThread;
    }

    /**
     * @param what names the work in the log, should the server stop before it is done
     * @return completes as {@code work} does, on the main thread
     */
    public <T> @NotNull CompletableFuture<T> track(@NotNull String what, @NotNull CompletableFuture<T> work) {
        CompletableFuture<T> finished = new CompletableFuture<>();
        Object key = new Object();
        this.open.put(key, what);
        work.whenComplete((value, failure) -> {
            this.done.add(() -> {
                this.open.remove(key);
                if (failure == null) {
                    finished.complete(value);
                } else {
                    finished.completeExceptionally(failure);
                }
            });
            try {
                this.mainThread.execute(this::finishNext);
            } catch (IllegalPluginAccessException ex) {
                // The plugin is being disabled; it stays in the queue for finish().
            }
        });
        return finished;
    }

    private void finishNext() {
        Runnable next = this.done.poll();
        if (next != null) {
            next.run();
        }
    }

    /**
     * Waits for all of it, and for any more it leads to, such as the refund of a payment.
     *
     * @return what was still running after {@code limit}
     */
    public @NotNull List<String> finish(@NotNull Duration limit) {
        long end = System.nanoTime() + limit.toNanos();
        try {
            while (!this.open.isEmpty()) {
                Runnable next = this.done.poll(end - System.nanoTime(), TimeUnit.NANOSECONDS);
                if (next == null) {
                    break;
                }
                next.run();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return List.copyOf(this.open.values());
    }
}
