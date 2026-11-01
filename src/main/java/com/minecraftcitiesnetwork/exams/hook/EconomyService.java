package com.minecraftcitiesnetwork.exams.hook;

import com.minecraftcitiesnetwork.exams.util.State;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public interface EconomyService extends State {

    boolean supportsAsyncOperations();

    boolean charge(@NotNull OfflinePlayer player, double amount);

    boolean charge(@NotNull Player player, double amount);

    boolean deposit(@NotNull OfflinePlayer player, double amount);

    boolean deposit(@NotNull Player player, double amount);

    double balance(@NotNull Player player);

    double balance(@NotNull OfflinePlayer player);

    default CompletableFuture<Double> balanceAsync(@NotNull OfflinePlayer player) {
        return CompletableFuture.completedFuture(balance(player));
    }

    default CompletableFuture<Boolean> chargeAsync(@NotNull OfflinePlayer player, double amount) {
        return CompletableFuture.completedFuture(charge(player, amount));
    }

    default CompletableFuture<Boolean> depositAsync(@NotNull OfflinePlayer player, double amount) {
        return CompletableFuture.completedFuture(deposit(player, amount));
    }

}
