package com.minecraftcitiesnetwork.exams.paper.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;

/**
 * Lets one click per player through in each window. Holding right-click sends a click every few
 * ticks, and each would reopen the exam or repeat why it cannot start. Main thread only.
 */
final class ClickDebounce {

    private final Map<UUID, Instant> lastAccepted = new HashMap<>();
    private final Duration window;
    private final Supplier<Instant> clock;

    ClickDebounce(@NotNull Duration window, @NotNull Supplier<Instant> clock) {
        this.window = window;
        this.clock = clock;
    }

    boolean accept(@NotNull UUID player) {
        Instant now = this.clock.get();
        Instant last = this.lastAccepted.get(player);
        if (last != null && now.isBefore(last.plus(this.window))) {
            return false;
        }
        this.lastAccepted.put(player, now);
        return true;
    }

    void forget(@NotNull UUID player) {
        this.lastAccepted.remove(player);
    }
}
