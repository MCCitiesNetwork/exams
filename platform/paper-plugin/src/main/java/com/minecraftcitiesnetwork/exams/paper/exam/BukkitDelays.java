package com.minecraftcitiesnetwork.exams.paper.exam;

import java.time.Duration;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

/** {@link Delays} on Bukkit's scheduler, rounded up to whole ticks. */
public final class BukkitDelays implements Delays {

    private static final long MILLIS_PER_TICK = 50;

    private final Plugin plugin;

    public BukkitDelays(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull Scheduled schedule(@NotNull Duration delay, @NotNull Runnable task) {
        long ticks = Math.max(1, (delay.toMillis() + MILLIS_PER_TICK - 1) / MILLIS_PER_TICK);
        BukkitTask scheduled = this.plugin.getServer().getScheduler().runTaskLater(this.plugin, task, ticks);
        return scheduled::cancel;
    }
}
