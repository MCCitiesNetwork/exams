package com.minecraftcitiesnetwork.exams.core.config;

import java.util.Arrays;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** How a setting's place in a file is written in warnings. */
public final class ConfigPaths {

    private ConfigPaths() {
    }

    /** @return the node's path joined with dots, such as {@code driver.meta.cost} */
    public static @NotNull String dotted(@NotNull ConfigurationNode node) {
        return Arrays.stream(node.path().array()).map(String::valueOf).collect(Collectors.joining("."));
    }
}
