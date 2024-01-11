package codes.bronze.mc.exams.hook;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public final class VaultEconomyService implements EconomyService {

    private Economy economy;

    @Override
    public void load() {
        final RegisteredServiceProvider<Economy> provider = Bukkit
                .getServer()
                .getServicesManager()
                .getRegistration(Economy.class);
        if (provider == null) {
            throw new IllegalStateException("server missing economy!");
        }

        this.economy = provider.getProvider();
    }

    @Override
    public void kill() {
        this.economy = null;
    }

    @Override
    public boolean supportsAsyncOperations() {
        return false;
    }

    @Override
    public boolean charge(final @NotNull OfflinePlayer player, final double amount) {
        return this.economy != null && this.economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    @Override
    public boolean charge(@NotNull final Player player, final double amount) {
        return this.economy != null && this.economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    @Override
    public boolean deposit(@NotNull final Player player, final double amount) {
        return this.economy != null && this.economy.depositPlayer(player, amount).transactionSuccess();
    }

    @Override
    public boolean deposit(@NotNull final OfflinePlayer player, final double amount) {
        return this.economy != null && this.economy.depositPlayer(player, amount).transactionSuccess();
    }

    @Override
    public double balance(@NotNull final Player player) {
        return this.economy.getBalance(player);
    }

    @Override
    public double balance(@NotNull final OfflinePlayer player) {
        return this.economy.getBalance(player);
    }

}
