package codes.bronze.mc.exams.util;

import org.bukkit.ChatColor;
import org.jetbrains.annotations.NotNull;

public final class Colors {

    @NotNull
    public static String color(@NotNull final String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    @NotNull
    public static String strip(@NotNull final String text) {
        return ChatColor.stripColor(color(text));
    }

}
