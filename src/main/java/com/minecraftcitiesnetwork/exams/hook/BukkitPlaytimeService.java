package com.minecraftcitiesnetwork.exams.hook;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class BukkitPlaytimeService implements PlaytimeService {

    @Override
    public long playTimeTicks(@NotNull final UUID player) {
        return playTimeTicks(Bukkit.getOfflinePlayer(player));
    }

    @Override
    public long playTimeTicks(@NotNull final OfflinePlayer offlinePlayer) {
        if (!offlinePlayer.hasPlayedBefore()) {
            return 0;
        }
        return offlinePlayer.getStatistic(Statistic.PLAY_ONE_MINUTE);
    }

    @Override
    public long playTimeMillis(@NotNull final UUID player) {
        return 1000 * playTimeTicks(player) / 20;
    }

    @Override
    public long playTimeMillis(@NotNull final OfflinePlayer offlinePlayer) {
        if (!offlinePlayer.hasPlayedBefore()) {
            return 0;
        }
        return 1000 * playTimeMillis(offlinePlayer.getUniqueId());
    }

}
