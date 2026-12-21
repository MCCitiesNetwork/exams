package com.minecraftcitiesnetwork.exams.api;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/** A read-only view of one player's attempt at one exam. */
public interface ExamAttempt {

    /** The exam's id: its key in the exam file. */
    @NotNull String examId();

    /** The exam's display name, as MiniMessage. */
    @NotNull String examName();

    @NotNull UUID playerId();

    /** Zero-based index of the question being answered; equals {@link #questionCount()} when all are answered. */
    int questionIndex();

    int questionCount();

    /** The share of questions answered correctly so far, from 0.0 to 1.0. */
    double score();

    /** Whether the score reaches the exam's pass mark. */
    boolean passed();
}
