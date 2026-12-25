package com.minecraftcitiesnetwork.exams.paper.economy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;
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
    private final Logger logger;
    /** Fee accounts that refused their last fee, each warned about once. Main thread only. */
    private final Set<String> refusing = new HashSet<>();

    /** @return null when no economy plugin registered with Vault. Call only when Vault is enabled. */
    public static @Nullable EconomyProvider find(@NotNull Server server, @NotNull Logger logger) {
        RegisteredServiceProvider<Economy> registration = server.getServicesManager().getRegistration(Economy.class);
        return registration == null ? null : new VaultEconomyProvider(registration.getProvider(), server, logger);
    }

    public VaultEconomyProvider(@NotNull Economy economy, @NotNull Server server, @NotNull Logger logger) {
        this.economy = economy;
        this.server = server;
        this.logger = logger;
    }

    @Override
    public @NotNull String name() {
        return "Vault (" + this.economy.getName() + ")";
    }

    @Override
    public @NotNull EconomyProvider reloaded(@NotNull String ownAccount) {
        EconomyProvider registered = find(this.server, this.logger);
        if (registered == null) {
            this.logger.warning("No economy plugin is registered with Vault any more, so exam fees still go through " + name());
            return this;
        }
        return registered;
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
            return new PaymentResult.Success(null);
        }
        EconomyResponse deposit;
        try {
            deposit = depositTo(account, amount);
        } catch (RuntimeException | LinkageError ex) {
            // Broken, rather than refusing: the player gets it back.
            putBack(() -> this.economy.depositPlayer(payer, amount), amount, player.toString(), memo);
            return new PaymentResult.Failed("The deposit to " + account + " failed: " + ex);
        }
        if (deposit.transactionSuccess()) {
            // So that refusing again is warned about again.
            this.refusing.remove(account);
            return new PaymentResult.Success(account);
        }
        // As in 1.x, the exam goes ahead. EssentialsX refuses a name until that player has joined.
        if (this.refusing.add(account)) {
            this.logger.warning("Vault refused the deposit to the fee account '" + account + "'"
                    + (deposit.errorMessage == null ? "" : " (" + deposit.errorMessage + ")")
                    + ", so its exam fees are taken from players and go to no account.");
        }
        // No account was paid, so a refund must not take it from this one.
        return new PaymentResult.Success(null);
    }

    @Override
    public @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount,
                                         @NotNull String memo) {
        if (account != null && TREASURY_ACCOUNT.matcher(account).matches()) {
            // Paid through Treasury, before the server fell back to Vault, which cannot reach that account.
            PaymentResult paid = refund(player, null, amount, memo);
            if (paid instanceof PaymentResult.Success) {
                this.logger.warning("Gave " + amount + " back to " + player + " through Vault (" + memo + "). The fee was paid to "
                        + "Treasury account " + account + ", which still has it");
            }
            return paid;
        }
        if (account != null) {
            EconomyResponse withdrawal = withdrawFrom(account, amount);
            if (!withdrawal.transactionSuccess()) {
                return failed(withdrawal, "withdrawal from " + account);
            }
        }
        EconomyResponse deposit = answered(() -> this.economy.depositPlayer(this.server.getOfflinePlayer(player), amount));
        if (!deposit.transactionSuccess()) {
            if (account != null) {
                putBack(() -> depositTo(account, amount), amount, account, memo);
            }
            return failed(deposit, "deposit");
        }
        return new PaymentResult.Success(account);
    }

    /** Undoes the first half of a payment whose second half failed. If that fails too, only the log knows where the money was. */
    private void putBack(@NotNull Supplier<EconomyResponse> deposit, double amount, @NotNull String holder, @NotNull String memo) {
        EconomyResponse returned = answered(deposit);
        if (!returned.transactionSuccess()) {
            this.logger.severe("Took " + amount + " from " + holder + " (" + memo + ") and could not put it back: "
                    + returned.errorMessage);
        }
    }

    /** What the economy plugin answers; one that throws has refused, so that money already moved is still put back. */
    private static @NotNull EconomyResponse answered(@NotNull Supplier<EconomyResponse> call) {
        try {
            return call.get();
        } catch (RuntimeException | LinkageError ex) {
            return new EconomyResponse(0, 0, EconomyResponse.ResponseType.FAILURE, ex.toString());
        }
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
