package com.minecraftcitiesnetwork.exams.paper.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * {@link Delays} that never run early. The server's scheduler counts ticks, which pass faster than 20
 * a second under {@code /tick rate}, {@code /tick sprint} or while the server catches up after a lag
 * spike; a task that comes up before its time waits for what is left. On a slow server it runs late.
 */
public final class WallClockDelays implements Delays {

    private final Delays ticks;
    private final Supplier<Instant> clock;

    public WallClockDelays(@NotNull Delays ticks, @NotNull Supplier<Instant> clock) {
        this.ticks = ticks;
        this.clock = clock;
    }

    @Override
    public @NotNull Scheduled schedule(@NotNull Duration delay, @NotNull Runnable task) {
        return new Waiting(this.clock.get().plus(delay), task).start(delay);
    }

    /** Used on the main thread only, like every {@link Delays}. */
    private final class Waiting implements Scheduled {

        private final Instant due;
        private final Runnable task;
        private Scheduled current;

        Waiting(@NotNull Instant due, @NotNull Runnable task) {
            this.due = due;
            this.task = task;
        }

        @NotNull Waiting start(@NotNull Duration delay) {
            this.current = WallClockDelays.this.ticks.schedule(delay, this::run);
            return this;
        }

        private void run() {
            Instant now = WallClockDelays.this.clock.get();
            if (now.isBefore(this.due)) {
                start(Duration.between(now, this.due));
            } else {
                this.task.run();
            }
        }

        @Override
        public void cancel() {
            this.current.cancel();
        }
    }
}
