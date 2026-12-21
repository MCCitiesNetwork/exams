package com.minecraftcitiesnetwork.exams.paper.economy;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Where exam fees are paid: Treasury when installed, Vault otherwise. Amounts are already rounded. */
public interface EconomyProvider {

    @NotNull String name();

    /** True when calls do IO and must run off the main thread; false when they must run on it. */
    boolean blocking();

    /**
     * Takes a fee from the player and pays it to {@code account}.
     *
     * @param account the exam's fee account by name, or null for the plugin's own
     */
    @NotNull PaymentResult charge(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo);

    /** Gives a fee back: from {@code account} to the player, the reverse of {@link #charge}. */
    @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo);
}
