package com.minecraftcitiesnetwork.exams.paper.economy;

import io.paradaux.treasury.api.TreasuryApi;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the Treasury provider. Call it only after checking the Treasury plugin is enabled, and
 * catch {@link LinkageError}: loading this class is what first touches Treasury's types.
 */
public final class TreasuryProviderFactory {

    private TreasuryProviderFactory() {
    }

    /** @return null when the Treasury plugin is loaded but has not registered its API. Does Treasury IO. */
    public static @Nullable EconomyProvider create(@NotNull Server server, @NotNull String accountName,
                                                   @NotNull Logger logger) {
        RegisteredServiceProvider<TreasuryApi> registration = server.getServicesManager().getRegistration(TreasuryApi.class);
        if (registration == null) {
            return null;
        }
        return TreasuryEconomyProvider.create(registration.getProvider(), accountName, logger);
    }
}
