package codes.bronze.mc.exams.hook.event;

import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.hook.event.base.ExamEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public final class ExamCommenceEvent extends ExamEvent implements Cancellable {

    private boolean cancelled;


    @Contract(pure = true)
    public ExamCommenceEvent(@NotNull final Exam exam, @NotNull final Player player) {
        super(exam, player);
    }


    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(final boolean cancel) {
        this.cancelled = cancel;
    }

}
