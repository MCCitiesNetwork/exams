package codes.bronze.mc.exams.hook;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedDataManager;
import net.luckperms.api.cacheddata.CachedPermissionData;
import net.luckperms.api.model.user.User;
import net.luckperms.api.model.user.UserManager;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;


public class LuckPermsPermissionService implements PermissionService {

    private LuckPerms luckPerms;
    private UserManager userManager;

    public LuckPermsPermissionService() {
    }

    public static boolean hasPermission(User user, String permission) {
        final CachedDataManager dataManager = user.getCachedData();
        final CachedPermissionData permissionData = dataManager.getPermissionData();
        return permissionData.checkPermission(permission).asBoolean();
    }

    @Override
    public void load() {
        luckPerms = LuckPermsProvider.get();
        userManager = luckPerms.getUserManager();
    }

    @Override
    public void kill() {

    }

    @Override
    public boolean supportsAsyncOperations() {
        return true;
    }

    @Override
    public boolean hasPermission(final OfflinePlayer offlinePlayer, final String permission) {
        if (offlinePlayer.isOnline()) {
            return hasPermission((Player) offlinePlayer, permission);
        }
        final UUID uuid = offlinePlayer.getUniqueId();
        User user = userManager.getUser(uuid);
        if (user == null) {
            user = userManager.loadUser(offlinePlayer.getUniqueId()).join();
        }
        return hasPermission(user, permission);
    }

    @Override
    public CompletableFuture<Boolean> hasPermissionAsync(
            final OfflinePlayer offlinePlayer,
            final String permission
    ) {
        final UUID uuid = offlinePlayer.getUniqueId();
        User user = userManager.getUser(uuid);
        if (user != null) {
            return CompletableFuture.completedFuture(hasPermission(user, permission));
        } else {
            return userManager.loadUser(uuid).thenApply(user1 -> hasPermission(user1, permission));
        }
    }

    @Override
    public boolean hasPermission(final Player player, final String permission) {
        final User user = luckPerms.getPlayerAdapter(Player.class).getUser(player);
        return hasPermission(user, permission);
    }

}
