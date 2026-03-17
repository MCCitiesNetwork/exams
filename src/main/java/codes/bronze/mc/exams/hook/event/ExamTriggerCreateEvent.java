package codes.bronze.mc.exams.hook.event;

import codes.bronze.mc.exams.hook.event.base.ExamTriggerEvent;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Fired when an exam trigger block is created.
 */
public final class ExamTriggerCreateEvent extends ExamTriggerEvent {

    public ExamTriggerCreateEvent(@NotNull final Block block, @NotNull final Player player) {
        super(block, player);
    }
}

