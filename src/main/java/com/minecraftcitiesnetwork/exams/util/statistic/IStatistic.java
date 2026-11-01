package com.minecraftcitiesnetwork.exams.util.statistic;

import net.kyori.adventure.key.Key;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface IStatistic<T> {

    @NotNull Class<T> type();

    @NotNull Key key();

    @NotNull String name();

    @Nullable T value(@NotNull OfflinePlayer offlinePlayer);

}
