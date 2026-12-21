package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.api.event.ExamTriggerRemoveEvent;
import com.minecraftcitiesnetwork.exams.core.storage.TriggerPosition;
import com.minecraftcitiesnetwork.exams.paper.command.ExamsPermissions;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.trigger.Positions;
import com.minecraftcitiesnetwork.exams.paper.trigger.TriggerService;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

/**
 * Exam blocks and the player lifecycle. Each handler reads plain values off its event and hands
 * them to a service, which is where the tested logic lives.
 */
public final class ExamListener implements Listener {

    private final ExamService exams;
    private final TriggerService triggers;
    private final HistoryService history;
    private final Logger logger;

    public ExamListener(@NotNull ExamService exams, @NotNull TriggerService triggers, @NotNull HistoryService history,
                        @NotNull Logger logger) {
        this.exams = exams;
        this.triggers = triggers;
        this.history = history;
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(@NotNull PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        // The off hand fires a second event for the same click.
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || block == null) {
            return;
        }
        Optional<String> examId = this.triggers.examAt(Positions.of(block));
        if (examId.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        UUID player = event.getPlayer().getUniqueId();
        this.exams.start(player, examId.get()).exceptionally(failure -> {
            this.logger.log(Level.SEVERE, "Starting " + examId.get() + " for " + player + " failed", failure);
            return new ExamService.StartResult.Error();
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(@NotNull BlockBreakEvent event) {
        TriggerPosition position = Positions.of(event.getBlock());
        Optional<String> examId = this.triggers.examAt(position);
        if (examId.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission(ExamsPermissions.DELTRIGGER)) {
            event.setCancelled(true);
            return;
        }
        ExamTriggerRemoveEvent remove = new ExamTriggerRemoveEvent(event.getBlock(), player, examId.get());
        player.getServer().getPluginManager().callEvent(remove);
        if (remove.isCancelled()) {
            event.setCancelled(true);
            return;
        }
        this.triggers.remove(position).thenAccept(result -> {
            if (result instanceof TriggerService.RemoveResult.Failed failed) {
                this.logger.log(Level.SEVERE, "The broken exam block at " + position + " could not be deleted; it is "
                        + "back in memory and starts " + examId.get() + " again", failed.cause());
            }
        });
    }

    @EventHandler
    public void onJoin(@NotNull PlayerJoinEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        this.history.load(player);
        this.exams.join(player);
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        this.exams.quit(player);
        this.history.forget(player);
    }
}
