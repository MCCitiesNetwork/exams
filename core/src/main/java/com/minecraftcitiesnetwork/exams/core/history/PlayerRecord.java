package com.minecraftcitiesnetwork.exams.core.history;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;

/** Every exam one player has attempted. Immutable: {@link #with} returns a new record. */
public final class PlayerRecord {

    private final Map<String, ExamRecord> exams;

    private PlayerRecord(@NotNull Map<String, ExamRecord> exams) {
        this.exams = Map.copyOf(exams);
    }

    public static @NotNull PlayerRecord of(@NotNull List<AttemptRecord> attempts) {
        Map<String, ExamRecord> exams = new HashMap<>();
        for (AttemptRecord attempt : attempts) {
            exams.put(attempt.examId(), exams.getOrDefault(attempt.examId(), ExamRecord.NONE).with(attempt));
        }
        return new PlayerRecord(exams);
    }

    /** From one summary per exam, as the database adds them up. */
    public static @NotNull PlayerRecord ofSummaries(@NotNull Map<String, ExamRecord> exams) {
        return new PlayerRecord(exams);
    }

    public @NotNull PlayerRecord with(@NotNull AttemptRecord attempt) {
        Map<String, ExamRecord> exams = new HashMap<>(this.exams);
        exams.put(attempt.examId(), exam(attempt.examId()).with(attempt));
        return new PlayerRecord(exams);
    }

    /** @return the summary for one exam; {@link ExamRecord#NONE} if never attempted */
    public @NotNull ExamRecord exam(@NotNull String examId) {
        return this.exams.getOrDefault(examId, ExamRecord.NONE);
    }
}
