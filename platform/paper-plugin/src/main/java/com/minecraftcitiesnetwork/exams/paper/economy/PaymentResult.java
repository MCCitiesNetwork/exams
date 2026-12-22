package com.minecraftcitiesnetwork.exams.paper.economy;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The outcome of moving money. Callers switch on it so every outcome gets its own reply. */
public sealed interface PaymentResult {

    /**
     * @param account where a fee went, for {@link EconomyProvider#refund} to take it back from; null
     *                when it went to no account. Not always the one asked for, which may not exist.
     */
    record Success(@Nullable String account) implements PaymentResult {
    }

    record InsufficientFunds() implements PaymentResult {
    }

    /** @param reason from the provider, for the log; never shown to players */
    record Failed(@NotNull String reason) implements PaymentResult {
    }
}
