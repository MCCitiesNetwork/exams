package com.minecraftcitiesnetwork.exams.paper.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurationNode;

/** Finds settings a bundled file has and the operator's lacks: what an upgrade added. */
public final class ConfigKeyGaps {

    private ConfigKeyGaps() {
    }

    /** @return dotted paths of leaves in {@code bundled} that {@code operator} lacks, sorted; a list counts as one leaf */
    public static @NotNull List<String> missingKeys(@NotNull ConfigurationNode bundled, @NotNull ConfigurationNode operator) {
        List<String> missing = new ArrayList<>();
        collect(bundled, operator, missing);
        missing.sort(null);
        return missing;
    }

    private static void collect(@NotNull ConfigurationNode bundled, @NotNull ConfigurationNode operator,
                                @NotNull List<String> missing) {
        if (!bundled.isMap()) {
            if (operator.virtual()) {
                missing.add(Arrays.stream(bundled.path().array()).map(String::valueOf).collect(Collectors.joining(".")));
            }
            return;
        }
        for (ConfigurationNode child : bundled.childrenMap().values()) {
            collect(child, operator.node(child.key()), missing);
        }
    }
}
