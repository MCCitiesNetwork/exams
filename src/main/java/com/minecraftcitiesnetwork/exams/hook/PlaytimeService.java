package com.minecraftcitiesnetwork.exams.hook;

import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface PlaytimeService {

    long playTimeTicks(@NotNull UUID player);

    long playTimeTicks(@NotNull OfflinePlayer offlinePlayer);

    long playTimeMillis(@NotNull UUID player);

    long playTimeMillis(@NotNull OfflinePlayer offlinePlayer);

}
