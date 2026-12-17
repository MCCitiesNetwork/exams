package com.minecraftcitiesnetwork.exams.data.predicate;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

public class PlaceholderPredicate implements ExamPredicate {

    private static final Pattern NUMBER = Pattern.compile("[+-]?(\\d{1,3}(,\\d{3})+|\\d+)(\\.\\d+)?");
    private static final Component DEFAULT_MESSAGE = MiniMessage.miniMessage()
            .deserialize("<red>Requirement not met: %placeholder% must be %operator% %required% (currently %actual%).");
    private static final String KEY_PLACEHOLDER = "placeholder";
    private static final String KEY_VALUE = "value";
    private static final String KEY_OPERATOR = "operator";
    private static final String KEY_ERROR_MESSAGE = "error-message";

    private final String placeholder;
    private final String value;
    private final StatisticsPredicate.Operator operator;
    private final Component errorMessage;
    private final AtomicBoolean warnedUnresolved = new AtomicBoolean();

    public PlaceholderPredicate(@NotNull ConfigurationSection section) throws IllegalArgumentException {
        final String rawPlaceholder = section.getString(KEY_PLACEHOLDER);
        if (rawPlaceholder == null) {
            throw new IllegalArgumentException("Invalid serial: placeholder is null!");
        }
        this.placeholder = rawPlaceholder;
        final String rawValue = section.getString(KEY_VALUE);
        if (rawValue == null) {
            throw new IllegalArgumentException("Invalid serial: value is null!");
        }
        this.value = rawValue;
        final String rawOperator = section.getString(KEY_OPERATOR);
        if (rawOperator == null) {
            throw new IllegalArgumentException("Invalid serial: operator is null!");
        }
        this.operator = StatisticsPredicate.Operator.valueOf(rawOperator.toUpperCase());
        final String rawMessage = section.getString(KEY_ERROR_MESSAGE);
        this.errorMessage = rawMessage == null ? DEFAULT_MESSAGE : MiniMessage.miniMessage().deserialize(rawMessage);
        warnIfPlaceholderApiMissing();
    }

    public PlaceholderPredicate(
            @NotNull String placeholder,
            @NotNull StatisticsPredicate.Operator operator,
            @NotNull String value,
            @NotNull Component errorMessage
    ) {
        this.placeholder = placeholder;
        this.operator = operator;
        this.value = value;
        this.errorMessage = errorMessage;
        warnIfPlaceholderApiMissing();
    }

    private void warnIfPlaceholderApiMissing() {
        if (!isPlaceholderApiAvailable()) {
            Bukkit.getLogger().warning("An exam uses the placeholder predicate '" + this.placeholder
                    + "' but PlaceholderAPI is not enabled. Players will not be able to pass it.");
        }
    }

    /**
     * Fails closed when PlaceholderAPI is missing, so an exam never silently loses a requirement.
     */
    @Override
    public boolean test(@NotNull final Player player) {
        if (!isPlaceholderApiAvailable()) {
            return false;
        }
        final String actual = resolve(player);
        if (actual.equals(this.placeholder.trim())) {
            // PlaceholderAPI returns the raw text when no expansion handles it.
            if (this.warnedUnresolved.compareAndSet(false, true)) {
                Bukkit.getLogger().warning("The placeholder '" + this.placeholder
                        + "' did not resolve. Is its PlaceholderAPI expansion installed?");
            }
            return false;
        }
        final BigDecimal actualNumber = parseNumber(actual);
        final BigDecimal expectedNumber = parseNumber(this.value);
        if (actualNumber != null && expectedNumber != null) {
            final int comparison = actualNumber.compareTo(expectedNumber);
            return switch (this.operator) {
                case EQUAL -> comparison == 0;
                case LESS_THAN -> comparison < 0;
                case GREATER_THAN -> comparison > 0;
            };
        }
        // Non-numeric values can only be checked for equality.
        return this.operator == StatisticsPredicate.Operator.EQUAL && actual.equalsIgnoreCase(this.value.trim());
    }

    private static boolean isPlaceholderApiAvailable() {
        return Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    private @NotNull String resolve(@NotNull Player player) {
        return PlaceholderAPI.setPlaceholders(player, this.placeholder).trim();
    }

    private static @Nullable BigDecimal parseNumber(@NotNull String raw) {
        final String trimmed = raw.trim();
        return NUMBER.matcher(trimmed).matches() ? new BigDecimal(trimmed.replace(",", "")) : null;
    }

    @Override
    public @NotNull Component errorMessage() {
        return this.errorMessage;
    }

    @Override
    public @NotNull Component errorMessage(@NotNull final Player player) {
        if (!isPlaceholderApiAvailable()) {
            return Component.text("This requirement cannot be checked because PlaceholderAPI is not installed.");
        }
        final Component actual = LegacyComponentSerializer.legacySection().deserialize(resolve(player));
        return this.errorMessage
                .replaceText(builder -> builder.match("%placeholder%").replacement(this.placeholder))
                .replaceText(builder -> builder.match("%required%").replacement(this.value))
                .replaceText(builder -> builder.match("%operator%").replacement(this.operator.niceName()))
                .replaceText(builder -> builder.match("%actual%").replacement(actual));
    }

    @Override
    public void saveTo(@NotNull ConfigurationSection section) {
        section.set(KEY_PLACEHOLDER, this.placeholder);
        section.set(KEY_OPERATOR, this.operator.name());
        section.set(KEY_VALUE, this.value);
        section.set(KEY_ERROR_MESSAGE, MiniMessage.miniMessage().serialize(this.errorMessage));
    }

}
