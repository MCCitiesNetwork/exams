package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.storage.ExamBlockPosition;
import com.minecraftcitiesnetwork.exams.paper.command.ExamsPermissions;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.block.Positions;
import com.minecraftcitiesnetwork.exams.paper.block.ExamBlockService;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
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

    private static final Duration CLICK_WINDOW = Duration.ofMillis(500);

    private final ClickDebounce clicks = new ClickDebounce(CLICK_WINDOW, Instant::now);
    private final ExamService exams;
    private final ExamBlockService examBlocks;
    private final HistoryService history;
    private final Logger logger;

    public ExamListener(@NotNull ExamService exams, @NotNull ExamBlockService examBlocks, @NotNull HistoryService history,
                        @NotNull Logger logger) {
        this.exams = exams;
        this.examBlocks = examBlocks;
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
        Optional<String> examId = this.examBlocks.examAt(Positions.of(block));
        if (examId.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        UUID player = event.getPlayer().getUniqueId();
        if (!this.clicks.accept(player)) {
            return;
        }
        this.exams.start(player, examId.get()).whenComplete((result, failure) -> {
            if (failure != null) {
                this.logger.log(Level.SEVERE, "Starting " + examId.get() + " for " + player + " failed", failure);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(@NotNull BlockBreakEvent event) {
        ExamBlockPosition position = Positions.of(event.getBlock());
        Optional<String> examId = this.examBlocks.examAt(position);
        if (examId.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission(ExamsPermissions.REMOVE)) {
            event.setCancelled(true);
            return;
        }
        CompletableFuture<ExamBlockService.RemoveResult> removing = this.examBlocks.remove(position, player.getUniqueId());
        // A refusal completes at once, while the block can still be kept.
        if (removing.getNow(null) instanceof ExamBlockService.RemoveResult.Cancelled) {
            event.setCancelled(true);
            return;
        }
        removing.thenAccept(result -> {
            if (result instanceof ExamBlockService.RemoveResult.Failed failed) {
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
        this.clicks.forget(player);
    }
}
