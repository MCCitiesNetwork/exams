package com.minecraftcitiesnetwork.exams.paper.command;

/** How {@code /exams reload} went. On failure the previous settings, messages and exams stay. */
public sealed interface ReloadResult {

    record Reloaded(int exams) implements ReloadResult {
    }

    record Failed() implements ReloadResult {
    }
}
