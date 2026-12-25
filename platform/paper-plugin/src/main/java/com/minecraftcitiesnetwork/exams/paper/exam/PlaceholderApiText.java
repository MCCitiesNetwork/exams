package com.minecraftcitiesnetwork.exams.paper.exam;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/** The one place outside the expansion that names PlaceholderAPI. Use it only when PlaceholderAPI is enabled. */
public final class PlaceholderApiText {

    private PlaceholderApiText() {
    }

    public static @NotNull String fill(@NotNull OfflinePlayer player, @NotNull String text) {
        return PlaceholderAPI.setPlaceholders(player, text);
    }
}
