package com.minecraftcitiesnetwork.exams.paper.economy;

import java.util.UUID;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Where exam fees are paid: Treasury when installed, Vault otherwise. Amounts are already rounded. */
public interface EconomyProvider {

    /**
     * How Treasury names an account it paid: by id. Kept here, apart from Treasury's own types, so
     * Vault knows one when a server has fallen back to it.
     */
    Pattern TREASURY_ACCOUNT = Pattern.compile("#(\\d+)");

    @NotNull String name();

    /**
     * This provider after a reload: accounts are looked up again, and fees that name none go to the
     * one called {@code ownAccount}. Does IO when {@link #blocking}. Fees already paid are refunded
     * from where they went. One that keeps nothing about accounts, such as Vault, stays as it is.
     */
    default @NotNull EconomyProvider reloaded(@NotNull String ownAccount) {
        return this;
    }

    /** True when calls do IO and must run off the main thread; false when they must run on it. */
    boolean blocking();

    /**
     * Takes a fee from the player and pays it to {@code account}.
     *
     * @param account the exam's fee account by name, or null for the plugin's own
     * @return with a success, the account that was paid
     */
    @NotNull PaymentResult charge(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo);

    /**
     * Gives a fee back, the reverse of {@link #charge}.
     *
     * @param account the one the charge's {@link PaymentResult.Success} named
     */
    @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo);
}
