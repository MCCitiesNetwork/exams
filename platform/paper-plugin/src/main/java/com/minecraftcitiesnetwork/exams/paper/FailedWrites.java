package com.minecraftcitiesnetwork.exams.paper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/**
 * Database writes that failed and must not be lost, tried again until they work. Call every method
 * on the IO thread. The caller warns about a failure once, when it adds it.
 *
 * @param <T> what is written
 */
public final class FailedWrites<T> {

    private final Consumer<T> write;
    private final Executor retry;
    private final Set<T> left = new LinkedHashSet<>();

    /**
     * @param write writes one, or throws
     * @param retry runs a task on the IO thread after a while
     */
    public FailedWrites(@NotNull Consumer<T> write, @NotNull Executor retry) {
        this.write = write;
        this.retry = retry;
    }

    /** One whose write has just failed. */
    public void add(@NotNull T failed) {
        if (this.left.isEmpty()) {
            this.retry.execute(this::tryLater);
        }
        this.left.add(failed);
    }

    /** It is written, or no longer needs to be. */
    public void remove(@NotNull T written) {
        this.left.remove(written);
    }

    /** What is still to be written, oldest failure first. */
    public @NotNull List<T> left() {
        return List.copyOf(this.left);
    }

    /** Tries each until one fails: the rest would most likely wait for the same lock. That one goes last next time. */
    public void tryNow() {
        for (T next : left()) {
            try {
                this.write.accept(next);
                this.left.remove(next);
            } catch (RuntimeException ex) {
                this.left.remove(next);
                this.left.add(next);
                return;
            }
        }
    }

    private void tryLater() {
        tryNow();
        if (!this.left.isEmpty()) {
            this.retry.execute(this::tryLater);
        }
    }
}
