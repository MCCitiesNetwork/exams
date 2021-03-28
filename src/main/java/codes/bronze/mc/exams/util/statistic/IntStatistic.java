package codes.bronze.mc.exams.util.statistic;

import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.jetbrains.annotations.NotNull;

public interface IntStatistic extends IStatistic<Integer> {

    @Override
    default @NotNull Class<Integer> type() {
        return int.class;
    }

    @Override
    default @NotNull Integer value(@NotNull OfflinePlayer offlinePlayer) {
        return intValue(offlinePlayer);
    }

    int intValue(@NotNull OfflinePlayer offlinePlayer);

}
