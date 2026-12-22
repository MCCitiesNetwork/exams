package com.minecraftcitiesnetwork.exams.paper.exam;

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** A live player's facts, for {@link RequirementEvaluator}. */
public final class PaperPlayerFacts implements PlayerFacts {

    private final Player player;
    private final @Nullable BiFunction<OfflinePlayer, String, String> placeholders;
    private final Logger logger;

    /** @param placeholders PlaceholderAPI's filler, or null when it is not installed */
    public PaperPlayerFacts(@NotNull Player player, @Nullable BiFunction<OfflinePlayer, String, String> placeholders,
                            @NotNull Logger logger) {
        this.player = player;
        this.placeholders = placeholders;
        this.logger = logger;
    }

    /**
     * Whether a statistic can be read without a block, item or entity: those need a qualifier
     * that exam files cannot give, and {@code getStatistic} throws without one.
     */
    public static boolean readable(@NotNull String statistic) {
        return untyped(statistic) != null;
    }

    private static @Nullable Statistic untyped(@NotNull String name) {
        try {
            Statistic statistic = Statistic.valueOf(name.toUpperCase(Locale.ROOT));
            return statistic.getType() == Statistic.Type.UNTYPED ? statistic : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    @Override
    public boolean hasPermission(@NotNull String node) {
        return this.player.hasPermission(node);
    }

    @Override
    public @NotNull OptionalInt statistic(@NotNull String statistic) {
        Statistic untyped = untyped(statistic);
        return untyped == null ? OptionalInt.empty() : OptionalInt.of(this.player.getStatistic(untyped));
    }

    @Override
    public @NotNull Optional<String> placeholder(@NotNull String text) {
        if (this.placeholders == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(this.placeholders.apply(this.player, text));
        } catch (RuntimeException | LinkageError ex) {
            this.logger.log(Level.WARNING, "Could not check " + text + " for " + this.player.getName(), ex);
            return Optional.empty();
        }
    }
}
