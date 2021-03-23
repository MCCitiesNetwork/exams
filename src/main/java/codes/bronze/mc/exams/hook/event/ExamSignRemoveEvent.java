package codes.bronze.mc.exams.hook.event;

import codes.bronze.mc.exams.hook.event.base.ExamSignEvent;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ExamSignRemoveEvent extends ExamSignEvent {

    public ExamSignRemoveEvent(@NotNull final Block block, @NotNull final Player player) {
        super(block, player);
    }

}
