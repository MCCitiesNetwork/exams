package com.minecraftcitiesnetwork.exams.probe;

import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import io.paradaux.treasury.model.economy.AccountType;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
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
     * @param holder a player's name, {@code gov:<name>} for a government account, or
     *     {@code exams:<name>} for one of Exams' own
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
        } else if (holder.startsWith("exams:")) {
            UUID owner = UUID.nameUUIDFromBytes("exams:fees".getBytes(StandardCharsets.UTF_8));
            account = api.getAccountsByTypeAndOwner(AccountType.SYSTEM, owner).stream()
                    .filter(own -> holder.substring("exams:".length()).equals(own.getDisplayName())).findFirst().orElse(null);
        } else {
            account = api.resolveOrCreatePersonal(Bukkit.getOfflinePlayer(holder).getUniqueId());
        }
        return account == null ? null : api.getBalanceByAccountId(account.getAccountId());
    }
}
