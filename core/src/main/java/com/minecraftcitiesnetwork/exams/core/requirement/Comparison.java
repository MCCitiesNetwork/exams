package com.minecraftcitiesnetwork.exams.core.requirement;

import java.util.Locale;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** How a player's value is compared with the value an exam requires. */
public enum Comparison {
    GREATER_THAN,
    EQUAL,
    LESS_THAN;

    /** Reads {@code GREATER_THAN}, {@code EQUAL} or {@code LESS_THAN}, ignoring case. */
    public static @NotNull Optional<Comparison> parse(@NotNull String raw) {
        try {
            return Optional.of(valueOf(raw.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** @param comparison the result of comparing the actual value with the required one, as by {@code compareTo} */
    public boolean test(int comparison) {
        return switch (this) {
            case GREATER_THAN -> comparison > 0;
            case EQUAL -> comparison == 0;
            case LESS_THAN -> comparison < 0;
        };
    }
}
