package com.minecraftcitiesnetwork.exams.paper.history;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@code %exams_...%} for PlaceholderAPI. Only this class names PlaceholderAPI types. */
public final class ExamsExpansion extends PlaceholderExpansion {

    private final HistoryService history;
    private final ExamPlaceholders placeholders;
    private final String version;

    public ExamsExpansion(@NotNull HistoryService history, @NotNull ExamPlaceholders placeholders, @NotNull String version) {
        this.history = history;
        this.placeholders = placeholders;
        this.version = version;
    }

    /**
     * Registers the expansion. Call only when PlaceholderAPI is enabled.
     *
     * @return unregisters it again
     */
    public static @NotNull Runnable register(@NotNull HistoryService history, @NotNull ExamPlaceholders placeholders,
                                             @NotNull String version) {
        ExamsExpansion expansion = new ExamsExpansion(history, placeholders, version);
        expansion.register();
        return expansion::unregister;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "exams";
    }

    @Override
    public @NotNull String getAuthor() {
        return "MCCitiesNetwork";
    }

    @Override
    public @NotNull String getVersion() {
        return this.version;
    }

    /** Registered by Exams, not loaded from PlaceholderAPI's folder: keep it across /papi reload. */
    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        Player online = player.getPlayer();
        return this.placeholders.value(params, this.history.recordOf(player.getUniqueId()),
                node -> online != null && online.hasPermission(node));
    }
}
