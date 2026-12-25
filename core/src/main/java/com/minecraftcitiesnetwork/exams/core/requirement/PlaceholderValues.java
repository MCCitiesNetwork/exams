package com.minecraftcitiesnetwork.exams.core.requirement;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Compares what a placeholder resolved to with the value an exam requires. */
public final class PlaceholderValues {

    private static final Pattern NUMBER = Pattern.compile("[+-]?(\\d{1,3}(,\\d{3})+|\\d+)(\\.\\d+)?");

    private PlaceholderValues() {
    }

    /**
     * Numbers compare as numbers. Anything else can only be equal, ignoring case and surrounding
     * spaces, because "greater than" means nothing for text.
     */
    public static boolean matches(@NotNull String actual, @NotNull Comparison comparison, @NotNull String required) {
        BigDecimal actualNumber = number(actual);
        BigDecimal requiredNumber = number(required);
        if (actualNumber != null && requiredNumber != null) {
            return comparison.test(actualNumber.compareTo(requiredNumber));
        }
        return comparison == Comparison.EQUAL
                && actual.trim().toLowerCase(Locale.ROOT).equals(required.trim().toLowerCase(Locale.ROOT));
    }

    private static @Nullable BigDecimal number(@NotNull String raw) {
        String trimmed = raw.trim();
        return NUMBER.matcher(trimmed).matches() ? new BigDecimal(trimmed.replace(",", "")) : null;
    }
}
