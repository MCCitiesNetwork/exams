package com.minecraftcitiesnetwork.exams.core.storage;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** A block's position, without the Bukkit types. */
public record ExamBlockPosition(@NotNull UUID worldUuid, int x, int y, int z) {
}
