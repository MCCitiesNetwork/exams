package com.minecraftcitiesnetwork.exams.data.predicate;

import com.minecraftcitiesnetwork.exams.util.statistic.IntStatistic;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public interface PredicateFactory {

    @NotNull PermissionPredicate createPermissionPredicate(
            @NotNull Collection<String> requiredNodes,
            @NotNull Component errorMessage,
            boolean inclusive
    );

    @NotNull StatisticsPredicate createStatisticsPredicate(
            @NotNull IntStatistic required,
            @NotNull Component errorMessage,
            @NotNull StatisticsPredicate.Operator operator,
            int value
    );

}
