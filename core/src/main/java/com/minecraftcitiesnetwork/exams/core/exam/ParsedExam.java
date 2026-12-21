package com.minecraftcitiesnetwork.exams.core.exam;

import org.jetbrains.annotations.NotNull;

/** One exam read from a file: usable, or not and why. */
public sealed interface ParsedExam {

    @NotNull String id();

    record Valid(@NotNull ExamDefinition exam) implements ParsedExam {

        @Override
        public @NotNull String id() {
            return this.exam.id();
        }
    }

    /** @param reason for the operator, naming the key at fault */
    record Invalid(@NotNull String id, @NotNull String reason) implements ParsedExam {
    }
}
