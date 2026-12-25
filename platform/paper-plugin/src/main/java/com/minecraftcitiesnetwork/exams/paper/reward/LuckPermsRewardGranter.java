package com.minecraftcitiesnetwork.exams.paper.reward;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.PermissionNode;
import net.luckperms.api.track.Track;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Rewards through LuckPerms, in one {@code modifyUser} so the player is saved once. Group removals
 * take temporary memberships too, as {@code lp user ... removetemp} did. Only this class names
 * LuckPerms types, so servers without it never load them.
 */
public final class LuckPermsRewardGranter implements RewardGranter {

    private final LuckPerms luckPerms;
    private final Logger logger;

    /** @return null when LuckPerms has not registered its API. Call only when LuckPerms is enabled. */
    public static @Nullable RewardGranter find(@NotNull Server server, @NotNull Logger logger) {
        RegisteredServiceProvider<LuckPerms> registration = server.getServicesManager().getRegistration(LuckPerms.class);
        return registration == null ? null : new LuckPermsRewardGranter(registration.getProvider(), logger);
    }

    public LuckPermsRewardGranter(@NotNull LuckPerms luckPerms, @NotNull Logger logger) {
        this.luckPerms = luckPerms;
        this.logger = logger;
    }

    @Override
    public @NotNull CompletableFuture<Void> grant(@NotNull UUID player, @NotNull RewardPlan plan) {
        Set<String> leaving = new HashSet<>(plan.removeGroups());
        for (String trackName : plan.clearTracks()) {
            Track track = this.luckPerms.getTrackManager().getTrack(trackName);
            if (track == null) {
                this.logger.warning("LuckPerms has no track called '" + trackName + "' to clear");
            } else {
                leaving.addAll(track.getGroups());
            }
        }
        AtomicReference<User> changed = new AtomicReference<>();
        return this.luckPerms.getUserManager().modifyUser(player, user -> {
            apply(user, plan, leaving);
            changed.set(user);
        }).thenRun(() -> tellOtherServers(changed.get()));
    }

    /** modifyUser only saves: without this a proxy or another server keeps the player's old groups until they reconnect. */
    private void tellOtherServers(@NotNull User user) {
        try {
            this.luckPerms.getMessagingService().ifPresent(messaging -> messaging.pushUserUpdate(user));
        } catch (RuntimeException ex) {
            // The rewards are granted and saved, so this is no failure of theirs.
            this.logger.log(Level.WARNING, "Could not tell other servers of the rewards of " + user.getUniqueId()
                    + "; they apply there once the player reconnects", ex);
        }
    }

    /** Removes, then adds: a group being added is kept even if it is removed or a cleared track holds it. */
    private void apply(@NotNull User user, @NotNull RewardPlan plan, @NotNull Set<String> leaving) {
        user.data().clear(NodeType.INHERITANCE.predicate(node -> leaving.contains(node.getGroupName())));
        for (String group : plan.addGroups()) {
            if (this.luckPerms.getGroupManager().getGroup(group) == null) {
                this.logger.warning("LuckPerms has no group called '" + group + "'; adding it to "
                        + user.getUniqueId() + " anyway");
            }
            user.data().add(InheritanceNode.builder(group).build());
        }
        for (String permission : plan.permissions()) {
            user.data().add(PermissionNode.builder(permission).build());
        }
    }
}
