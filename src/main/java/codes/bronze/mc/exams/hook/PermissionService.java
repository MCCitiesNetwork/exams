package codes.bronze.mc.exams.hook;

import codes.bronze.mc.exams.util.State;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;

public interface PermissionService extends State {

    boolean supportsAsyncOperations();

    boolean hasPermission(OfflinePlayer offlinePlayer, String permission);

    CompletableFuture<Boolean> hasPermissionAsync(OfflinePlayer offlinePlayer, String permission);

    boolean hasPermission(Player player, String permission);

}
