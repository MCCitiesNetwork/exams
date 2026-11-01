package com.minecraftcitiesnetwork.exams.data.predicate;

import net.kyori.adventure.text.Component;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface ExamPredicate {

    boolean test(@NotNull Player player);

    @NotNull Component errorMessage();

    @NotNull Component errorMessage(@NotNull Player player);

    void saveTo(@NotNull ConfigurationSection section);

}
