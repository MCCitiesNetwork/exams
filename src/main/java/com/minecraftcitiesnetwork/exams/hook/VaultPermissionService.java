package com.minecraftcitiesnetwork.exams.hook;

import net.milkbowl.vault.permission.Permission;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.concurrent.CompletableFuture;

public class VaultPermissionService implements PermissionService {

    private Permission permissionProvider;

    @Override
    public void load() {
        final RegisteredServiceProvider<Permission> provider = Bukkit
                .getServer()
                .getServicesManager()
                .getRegistration(Permission.class);
        if (provider == null) {
            throw new IllegalStateException("Server missing a permission integration!");
        }
        this.permissionProvider = provider.getProvider();
    }

    @Override
    public void kill() {
        // nothing to clean up
    }

    @Override
    public boolean supportsAsyncOperations() {
        return false;
    }

    @Override
    public boolean hasPermission(final OfflinePlayer offlinePlayer, final String permission) {
        return permissionProvider.playerHas(null, offlinePlayer, permission);
    }

    @Override
    public CompletableFuture<Boolean> hasPermissionAsync(
            final OfflinePlayer offlinePlayer,
            final String permission
    ) {
        return CompletableFuture.completedFuture(hasPermission(offlinePlayer, permission));
    }

    @Override
    public boolean hasPermission(final Player player, final String permission) {
        return permissionProvider.playerHas(player, permission);
    }

}
