package codes.bronze.mc.exams.hook.event;

import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.hook.event.base.ExamEvent;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public final class ExamConcludeEvent extends ExamEvent {

    @Contract(pure = true)
    public ExamConcludeEvent(@NotNull final Exam exam, @NotNull final Player player) {
        super(exam, player);
    }


    @Contract(pure = true)
    public boolean hasPassed() {
        return getExam().passing();
    }

    @Contract(pure = true)
    public boolean hasFailed() {
        return !hasPassed();
    }

}
