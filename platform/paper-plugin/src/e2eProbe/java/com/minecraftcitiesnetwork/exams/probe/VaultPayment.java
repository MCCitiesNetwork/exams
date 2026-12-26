package com.minecraftcitiesnetwork.exams.probe;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;

/** A payment through Vault, as Exams 1.x made. Only this class names Vault's types: the probe loads on servers without it. */
final class VaultPayment {

    private VaultPayment() {
    }

    /** Gives the player 1. Blocks on the economy's database; call it off the main thread. */
    static @NotNull EconomyResponse.ResponseType pay(@NotNull String player) {
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (registration == null) {
            throw new IllegalStateException("Vault has no economy");
        }
        return registration.getProvider().depositPlayer(Bukkit.getOfflinePlayer(player), 1).type;
    }
}
