package com.minecraftcitiesnetwork.exams.data;

import com.minecraftcitiesnetwork.exams.util.BlockPosition;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Persisted exam trigger mapping (block position -> exam name).
 * Replaces the old sign-specific data class.
 */
public final class TriggerData {

    public final @NotNull BlockPosition position;
    public final @NotNull String examName;

    public TriggerData(@NotNull final BlockPosition position, @NotNull final String examName) {
        this.position = position;
        this.examName = examName;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.position, this.examName);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TriggerData)) {
            return false;
        }

        final TriggerData that = (TriggerData) o;
        return Objects.equals(this.position, that.position) && Objects.equals(this.examName, that.examName);
    }
}

