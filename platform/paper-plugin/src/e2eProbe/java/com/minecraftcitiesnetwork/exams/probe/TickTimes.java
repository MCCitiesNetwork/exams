package com.minecraftcitiesnetwork.exams.probe;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import java.util.Locale;
import java.util.logging.Logger;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * The server's ticks since the last read: their average and the slowest. A listener of its own, so
 * it registers where Exams is off and the probe's Exams listeners cannot. Main thread only.
 */
final class TickTimes implements Listener {

    /** A tick this slow is logged, so it can be traced to what the server was doing then. */
    private static final double SLOW_TICK_MS = 100;

    private final Logger logger;
    private double slowestMs;
    private double totalMs;
    private int ticks;

    TickTimes(@NotNull Logger logger) {
        this.logger = logger;
    }

    @EventHandler
    public void onTickEnd(@NotNull ServerTickEndEvent event) {
        double duration = event.getTickDuration();
        this.slowestMs = Math.max(this.slowestMs, duration);
        this.totalMs += duration;
        this.ticks++;
        if (duration > SLOW_TICK_MS) {
            this.logger.info(String.format(Locale.ROOT, "PROBE slow tick %.2f ms (tick %d)", duration, event.getTickNumber()));
        }
    }

    /** The ticks since the last call, as {@code mspt=<average> max=<slowest> ticks=<count>}; starts over. */
    @NotNull String readAndReset() {
        String read = String.format(Locale.ROOT, "mspt=%.2f max=%.2f ticks=%d",
                this.ticks == 0 ? 0 : this.totalMs / this.ticks, this.slowestMs, this.ticks);
        this.slowestMs = 0;
        this.totalMs = 0;
        this.ticks = 0;
        return read;
    }
}
