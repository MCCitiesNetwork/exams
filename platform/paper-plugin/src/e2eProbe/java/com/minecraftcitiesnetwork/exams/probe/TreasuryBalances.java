package com.minecraftcitiesnetwork.exams.probe;

import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import java.math.BigDecimal;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reads balances through Treasury's own API. Treasury answers {@code /bal} after the command
 * returns, which RCON never sees, so the specs ask here. Only this class names Treasury's types:
 * the probe loads on servers without it.
 */
final class TreasuryBalances {

    private TreasuryBalances() {
    }

    /**
     * Blocks on Treasury's database; call it off the main thread.
     *
     * @param holder a player's name, or {@code gov:<name>} for a government account
     * @return null when Treasury or the account is missing
     */
    static @Nullable BigDecimal balance(@NotNull String holder) {
        RegisteredServiceProvider<TreasuryApi> registration = Bukkit.getServicesManager().getRegistration(TreasuryApi.class);
        if (registration == null) {
            return null;
        }
        TreasuryApi api = registration.getProvider();
        Account account;
        if (holder.startsWith("gov:")) {
            account = api.getGovernmentAccountByName(holder.substring("gov:".length()));
        } else {
            account = api.resolveOrCreatePersonal(Bukkit.getOfflinePlayer(holder).getUniqueId());
        }
        return account == null ? null : api.getBalanceByAccountId(account.getAccountId());
    }
}
