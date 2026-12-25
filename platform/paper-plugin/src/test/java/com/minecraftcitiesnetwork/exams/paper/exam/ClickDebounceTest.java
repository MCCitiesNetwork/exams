package com.minecraftcitiesnetwork.exams.paper.exam;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ClickDebounceTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-21T12:00:00Z");

    private Instant now = T0;
    private final ClickDebounce debounce = new ClickDebounce(Duration.ofMillis(500), () -> this.now);

    @Test
    void aSecondClickInsideTheWindowIsIgnoredAndOneAtItsEndCounts() {
        Assertions.assertTrue(this.debounce.accept(PLAYER));
        this.now = T0.plusMillis(499);
        Assertions.assertFalse(this.debounce.accept(PLAYER));
        this.now = T0.plusMillis(500);
        Assertions.assertTrue(this.debounce.accept(PLAYER));
    }

    @Test
    void playersAreDebouncedApartAndForgettingOneClearsIt() {
        Assertions.assertTrue(this.debounce.accept(PLAYER));
        Assertions.assertTrue(this.debounce.accept(UUID.randomUUID()));
        this.debounce.forget(PLAYER);
        Assertions.assertTrue(this.debounce.accept(PLAYER));
    }
}
