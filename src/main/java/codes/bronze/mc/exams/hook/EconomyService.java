package codes.bronze.mc.exams.hook;

import codes.bronze.mc.exams.util.State;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public interface EconomyService extends State {

    boolean supportsAsyncOperations();

    boolean charge(@NotNull OfflinePlayer player, double amount);

    boolean charge(@NotNull Player player, double amount);

    double balance(@NotNull Player player);

    double balance(@NotNull OfflinePlayer player);

    CompletableFuture<Double> balanceAsync(@NotNull OfflinePlayer player);

    CompletableFuture<Boolean> chargeAsync(@NotNull OfflinePlayer player, double amount);

}
