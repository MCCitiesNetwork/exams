package codes.bronze.mc.exams.data.predicate;

import codes.bronze.mc.exams.util.TextUtil;
import codes.bronze.mc.exams.util.statistic.IntStatistic;
import codes.bronze.mc.exams.util.statistic.StatisticsAdapter;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Statistic;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.concurrent.TimeUnit;

public class StatisticsPredicate implements ExamPredicate {

    private static final String KEY_STATISTIC = "statistic";
    private static final String KEY_VALUE = "value";
    private static final String KEY_OPERATOR = "operator";
    private static final String KEY_ERROR_MESSAGE = "error-message";

    private final IntStatistic requiredStatistic;
    private final int value;
    private final Operator operator;
    private final Component errorMessage;

    public StatisticsPredicate(@NotNull ConfigurationSection section) throws IllegalArgumentException {
        final String rawStatistic = section.getString(KEY_STATISTIC);
        if (rawStatistic == null) {
            throw new IllegalArgumentException("Invalid serial: statistic is null!");
        }
        this.requiredStatistic = resolveBukkitStatistic(Key.key(rawStatistic.toLowerCase()));
        this.value = section.getInt(KEY_VALUE);
        final String rawOperator = section.getString(KEY_OPERATOR);
        if (rawOperator == null) {
            throw new IllegalArgumentException("Invalid serial: operator is null!");
        }
        this.operator = Operator.valueOf(rawOperator.toUpperCase());
        final String rawMessage = section.getString(KEY_ERROR_MESSAGE);
        if (rawMessage == null) {
            this.errorMessage = Component.empty();
        } else if (TextUtil.isLegacy(rawMessage)) {
            this.errorMessage = LegacyComponentSerializer.legacyAmpersand().deserialize(rawMessage);
        } else {
            this.errorMessage = MiniMessage.get().parse(rawMessage);
        }
    }

    public StatisticsPredicate(
            @NotNull IntStatistic required,
            @NotNull Operator operator,
            @NotNull Component errorMessage,
            int value
    ) {
        this.requiredStatistic = required;
        this.operator = operator;
        this.value = value;
        this.errorMessage = errorMessage;
    }

    private static IntStatistic resolveBukkitStatistic(@NotNull Key raw) throws IllegalArgumentException {
        final org.bukkit.Statistic bukkitStatistic = org.bukkit.Statistic.valueOf(raw.value().toUpperCase());
        return StatisticsAdapter.adapt(bukkitStatistic);
    }

    @Override
    public boolean test(@NotNull final Player player) {
        final int actual = this.requiredStatistic.intValue(player);
        switch (this.operator) {
            case EQUAL:
                return actual == this.value;
            case LESS_THAN:
                return actual < this.value;
            case GREATER_THAN:
                return actual > this.value;
            default:
                throw new IllegalStateException("Unknown operator: " + this.operator.name());
        }
    }

    @Override
    public @NotNull Component errorMessage() {
        return this.errorMessage;
    }

    @Override
    public @NotNull Component errorMessage(@NotNull final Player player) {
        final Component common = this.errorMessage
                .replaceText(builder -> builder.match("%required%").replacement(String.valueOf(this.value)))
                .replaceText(builder -> builder.match("%operator%").replacement(this.operator.niceName()));
        if (!requiredStatistic.key().equals(Statistic.PLAY_ONE_MINUTE.getKey())) {
            return common;
        }
        // FIXME make sure this isn't hard-coded

        final long millis = (long) this.value * 50;
        final long seconds = millis / 1000;
        final long minutesRemainder = seconds % 60;
        final long minutes = seconds / 60;
        final long hoursRemainder = minutes % 60;
        final long hours = minutes / 60;
        final long daysRemainder = hours % 24;
        final long days = hours / 24;

        final StringBuilder timeBuilder = new StringBuilder();
        if (days != 0) {
            timeBuilder.append(days).append(" days ");
            if (daysRemainder != 0) {
                timeBuilder.append(daysRemainder).append(" hours ");
            }
            if (hoursRemainder != 0) {
                timeBuilder.append(hoursRemainder).append(" minutes ");
            }
            if (minutesRemainder != 0) {
                timeBuilder.append(minutesRemainder).append(" seconds ");
            }
        } else if (hours != 0) {
            timeBuilder.append(hours).append(" hours ");
            if (hoursRemainder != 0) {
                timeBuilder.append(hoursRemainder).append(" minutes ");
            }
            if (minutesRemainder != 0) {
                timeBuilder.append(minutesRemainder).append(" seconds ");
            }
        } else if (minutes != 0) {
            timeBuilder.append(minutes).append(" minutes ");
            if (minutesRemainder != 0) {
                timeBuilder.append(minutesRemainder).append(" seconds ");
            }
        } else if (seconds != 0) {
            timeBuilder.append(seconds).append(" seconds ");
        } else {
            timeBuilder.append("unknown");
        }
        return common.replaceText(builder -> builder.match("%time_played%").replacement(timeBuilder.toString().trim()));
    }

    @Override
    public void saveTo(@NotNull ConfigurationSection section) {
        section.set(KEY_OPERATOR, this.operator.name());
        section.set(KEY_STATISTIC, this.requiredStatistic.key().asString());
        section.set(KEY_VALUE, this.value);
        section.set(KEY_ERROR_MESSAGE, MiniMessage.get().serialize(this.errorMessage));
    }

    public enum Operator {

        GREATER_THAN("greater than"),
        EQUAL("equal to"),
        LESS_THAN("less than");

        private final String niceName;

        Operator(@NotNull String name) {
            this.niceName = name;
        }

        @NotNull String niceName() {
            return this.niceName;
        }

    }

}
