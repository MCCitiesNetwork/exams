package com.minecraftcitiesnetwork.exams.util;

import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

public final class Format {

    private Format() {
        throw new IllegalArgumentException("Cannot instantiate static utility class");
    }

    @NotNull
    public static String encoded(@NotNull final Location location) {
        final World world = Objects.requireNonNull(location.getWorld());

        return String.format("%s:%d:%d:%d", world.getUID(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }


    @NotNull
    public static OptionalInt asResponseIdx(final char c) {
        final int index = 26 - ('z' - Character.toLowerCase(c)) - 1;
        if (index < 0 || index > 26) {
            return OptionalInt.empty();
        }

        return OptionalInt.of(index);
    }

    @NotNull
    public static Optional<Character> asResponseLet(final int i) {
        if (i < 0 || i > 25) {
            return Optional.empty();
        }

        return Optional.of((char) ('a' + i));
    }

}
