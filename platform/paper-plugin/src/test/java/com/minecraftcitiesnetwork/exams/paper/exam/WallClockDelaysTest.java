package com.minecraftcitiesnetwork.exams.paper.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class WallClockDelaysTest {

    private static final Instant T0 = Instant.parse("2026-12-22T12:00:00Z");

    private final AtomicReference<Instant> now = new AtomicReference<>(T0);
    /** What the tick scheduler was asked for, in order; the last is the one waiting. */
    private final List<Duration> asked = new ArrayList<>();
    private Runnable waiting;
    private boolean cancelled;
    private int ran;
    private final Delays delays = new WallClockDelays((delay, task) -> {
        this.asked.add(delay);
        this.waiting = task;
        return () -> this.cancelled = true;
    }, this.now::get);

    @Test
    void aTimerThatComesUpEarlyWaitsForTheRest() {
        this.delays.schedule(Duration.ofSeconds(600), () -> this.ran++);
        // Twice the tick rate: 600 seconds of ticks are over in 300.
        this.now.set(T0.plusSeconds(300));
        this.waiting.run();
        Assertions.assertEquals(0, this.ran);
        Assertions.assertEquals(List.of(Duration.ofSeconds(600), Duration.ofSeconds(300)), this.asked);
        this.now.set(T0.plusSeconds(600));
        this.waiting.run();
        Assertions.assertEquals(1, this.ran);
        Assertions.assertEquals(2, this.asked.size());
    }

    @Test
    void cancellingStopsTheTimerThatIsWaitingNow() {
        Delays.Scheduled scheduled = this.delays.schedule(Duration.ofSeconds(10), () -> this.ran++);
        this.waiting.run();
        scheduled.cancel();
        Assertions.assertTrue(this.cancelled);
    }
}
