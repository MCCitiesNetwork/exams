package com.minecraftcitiesnetwork.exams.paper.economy;

import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fees through Vault: withdrawn from the player and deposited to the fee account by name, which is
 * how Essentials addresses NPC accounts such as GovEducation. Vault providers expect the main
 * thread, so this is not blocking. Only this class names Vault types.
 */
public final class VaultEconomyProvider implements EconomyProvider {

    private final Economy economy;
    private final Server server;

    /** @return null when no economy plugin registered with Vault. Call only when Vault is enabled. */
    public static @Nullable EconomyProvider find(@NotNull Server server) {
        RegisteredServiceProvider<Economy> registration = server.getServicesManager().getRegistration(Economy.class);
        return registration == null ? null : new VaultEconomyProvider(registration.getProvider(), server);
    }

    public VaultEconomyProvider(@NotNull Economy economy, @NotNull Server server) {
        this.economy = economy;
        this.server = server;
    }

    @Override
    public @NotNull String name() {
        return "Vault (" + this.economy.getName() + ")";
    }

    @Override
    public boolean blocking() {
        return false;
    }

    @Override
    public @NotNull PaymentResult charge(@NotNull UUID player, @Nullable String account, double amount,
                                         @NotNull String memo) {
        OfflinePlayer payer = this.server.getOfflinePlayer(player);
        if (!this.economy.has(payer, amount)) {
            return new PaymentResult.InsufficientFunds();
        }
        EconomyResponse withdrawal = this.economy.withdrawPlayer(payer, amount);
        if (!withdrawal.transactionSuccess()) {
            return failed(withdrawal, "withdrawal");
        }
        if (account == null) {
            return new PaymentResult.Success();
        }
        EconomyResponse deposit = depositTo(account, amount);
        if (!deposit.transactionSuccess()) {
            // The account did not take it, so the player gets it back rather than paying for nothing.
            this.economy.depositPlayer(payer, amount);
            return failed(deposit, "deposit to " + account);
        }
        return new PaymentResult.Success();
    }

    @Override
    public @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount,
                                         @NotNull String memo) {
        if (account != null) {
            EconomyResponse withdrawal = withdrawFrom(account, amount);
            if (!withdrawal.transactionSuccess()) {
                return failed(withdrawal, "withdrawal from " + account);
            }
        }
        EconomyResponse deposit = this.economy.depositPlayer(this.server.getOfflinePlayer(player), amount);
        if (!deposit.transactionSuccess()) {
            if (account != null) {
                depositTo(account, amount);
            }
            return failed(deposit, "deposit");
        }
        return new PaymentResult.Success();
    }

    // Vault's name-based methods are deprecated, but they are the only way to reach an NPC account
    // such as GovEducation, which has no player behind it.
    @SuppressWarnings("deprecation")
    private @NotNull EconomyResponse depositTo(@NotNull String account, double amount) {
        return this.economy.depositPlayer(account, amount);
    }

    @SuppressWarnings("deprecation")
    private @NotNull EconomyResponse withdrawFrom(@NotNull String account, double amount) {
        return this.economy.withdrawPlayer(account, amount);
    }

    private static @NotNull PaymentResult failed(@NotNull EconomyResponse response, @NotNull String what) {
        return new PaymentResult.Failed("Vault refused the " + what
                + (response.errorMessage == null ? "" : ": " + response.errorMessage));
    }
}
