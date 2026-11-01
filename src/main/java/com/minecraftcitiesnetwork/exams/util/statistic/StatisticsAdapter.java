package com.minecraftcitiesnetwork.exams.util.statistic;

import net.kyori.adventure.key.Key;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.jetbrains.annotations.NotNull;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Objects;

public final class StatisticsAdapter {

    private StatisticsAdapter() {
        throw new IllegalArgumentException("Cannot instantiate static utility class");
    }

    public static @NotNull IntStatistic adapt(@NotNull Statistic statistic) {
        if (statistic.getType() != Statistic.Type.UNTYPED) {
            throw new IllegalArgumentException("Only untyped statistics are supported! Statistic: " + statistic.name());
        }
        return UntypedBukkitStatistic.INSTANCES.get(statistic);
    }

    private static class UntypedBukkitStatistic implements IntStatistic {

        private static final EnumMap<Statistic, IntStatistic> INSTANCES;

        static {
            INSTANCES = new EnumMap<>(Statistic.class);
            for (Statistic statistic : Statistic.values()) {
                if (statistic.getType() == Statistic.Type.UNTYPED) {
                    INSTANCES.put(statistic, new UntypedBukkitStatistic(statistic));
                }
            }
        }

        private final Statistic platform;
        private final Key key;

        private UntypedBukkitStatistic(@NotNull Statistic statistic) {
            this.platform = Objects.requireNonNull(statistic, "Statistic cannot be null!");
            this.key = statistic.getKey();
        }

        @Override
        public @NotNull Key key() {
            return this.key;
        }

        @Override
        public @NotNull String name() {
            return this.platform.name().toLowerCase(Locale.ROOT);
        }

        @Override
        public int intValue(@NotNull OfflinePlayer offlinePlayer) {
            return offlinePlayer.getStatistic(this.platform);

        }

    }

}
