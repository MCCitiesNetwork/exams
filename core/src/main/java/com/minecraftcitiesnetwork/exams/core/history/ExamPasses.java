package com.minecraftcitiesnetwork.exams.core.history;

import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

/**
 * What counts as having passed an exam: a recorded pass, or the permission a pass grants. Passes
 * from before 2.0 exist only as that permission.
 */
public final class ExamPasses {

    private ExamPasses() {
    }

    /** The node a pass grants. */
    public static @NotNull String node(@NotNull String examId) {
        return "exams.exam." + examId;
    }

    public static boolean passed(@NotNull ExamRecord record, @NotNull String examId, @NotNull Predicate<String> hasPermission) {
        return record.passed() || hasPermission.test(node(examId));
    }
}
