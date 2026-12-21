package com.minecraftcitiesnetwork.exams.paper.economy;

import org.jetbrains.annotations.NotNull;

/** The outcome of moving money. Callers switch on it so every outcome gets its own reply. */
public sealed interface PaymentResult {

    record Success() implements PaymentResult {
    }

    record InsufficientFunds() implements PaymentResult {
    }

    /** @param reason from the provider, for the log; never shown to players */
    record Failed(@NotNull String reason) implements PaymentResult {
    }
}
