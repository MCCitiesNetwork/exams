package com.minecraftcitiesnetwork.exams.paper.economy;

import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import io.paradaux.treasury.model.economy.AccountType;
import io.paradaux.treasury.model.economy.TransferRequest;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Fees through Treasury, as one ledger transfer each: from the player's personal account to the
 * exam's fee account. Every call does database IO, so callers run it off the main thread. Only
 * this class and {@link TreasuryProviderFactory} name Treasury types, so servers without Treasury
 * never load them.
 */
public final class TreasuryEconomyProvider implements EconomyProvider {

    /** Treasury cannot look SYSTEM accounts up by name, so Exams owns its account under this id. No player has it. */
    static final UUID ACCOUNT_OWNER = UUID.nameUUIDFromBytes("exams:fees".getBytes(StandardCharsets.UTF_8));
    /**
     * Owns the SYSTEM account Treasury makes for each plugin that pays through Vault, named after the plugin. Exams 1.x
     * paid that way, and no two SYSTEM accounts share a name, so Exams uses that one rather than fail to make its own.
     * Treasury's API does not name this id: it is VIRTUAL_TREASURY_INITIATOR in its TreasuryConstants.
     */
    static final UUID VAULT_ACCOUNT_OWNER = new UUID(0, 1);
    static final String PLUGIN_SYSTEM = "exams";

    private final TreasuryApi api;
    private final String accountName;
    private final int systemAccountId;
    private final Logger logger;
    /** Each named account found, by its id; dropped when a transfer to or from it fails, and by a reload. Payments thread only. */
    private final Map<String, Integer> destinations = new HashMap<>();
    /** Names not found, warned about once. They are looked up again each time, in case the account is made. Payments thread only. */
    private final Set<String> unresolved = new HashSet<>();

    TreasuryEconomyProvider(@NotNull TreasuryApi api, @NotNull String accountName, int systemAccountId, @NotNull Logger logger) {
        this.api = api;
        this.accountName = accountName;
        this.systemAccountId = systemAccountId;
        this.logger = logger;
    }

    /** Finds the SYSTEM account with this name, Exams' own or the one Treasury made for it, or creates it. Does Treasury IO. */
    static @NotNull TreasuryEconomyProvider create(@NotNull TreasuryApi api, @NotNull String accountName,
                                                   @NotNull Logger logger) {
        Account account = Stream.of(ACCOUNT_OWNER, VAULT_ACCOUNT_OWNER)
                .flatMap(owner -> api.getAccountsByTypeAndOwner(AccountType.SYSTEM, owner).stream())
                .filter(existing -> !existing.isArchived() && accountName.equals(existing.getDisplayName()))
                .findFirst()
                .orElse(null);
        if (account == null) {
            account = api.createAccount(AccountType.SYSTEM, ACCOUNT_OWNER, accountName);
            logger.info("Created the Treasury account '" + accountName + "' (#" + account.getAccountId() + ") for exam fees");
        }
        return new TreasuryEconomyProvider(api, accountName, account.getAccountId(), logger);
    }

    @Override
    public @NotNull String name() {
        return "Treasury";
    }

    @Override
    public @NotNull EconomyProvider reloaded(@NotNull String ownAccount) {
        // Always a new one, so no account is remembered from before: a name may lead elsewhere since.
        return ownAccount.equals(this.accountName)
                ? new TreasuryEconomyProvider(this.api, this.accountName, this.systemAccountId, this.logger)
                : create(this.api, ownAccount, this.logger);
    }

    @Override
    public boolean blocking() {
        return true;
    }

    @Override
    public @NotNull PaymentResult charge(@NotNull UUID player, @Nullable String account, double amount,
                                         @NotNull String memo) {
        return transfer(account, () -> {
            BigDecimal fee = BigDecimal.valueOf(amount);
            Account payer = this.api.resolveOrCreatePersonal(player);
            BigDecimal balance = this.api.getBalanceByAccountId(payer.getAccountId());
            if (balance == null || balance.compareTo(fee) < 0) {
                return new PaymentResult.InsufficientFunds();
            }
            int payee = destination(account);
            this.api.transfer(new TransferRequest(payer.getAccountId(), payee, fee, memo, player, null, PLUGIN_SYSTEM, null));
            // By id, as TREASURY_ACCOUNT: the name may lead to another account by the time of a refund.
            return new PaymentResult.Success("#" + payee);
        });
    }

    @Override
    public @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount,
                                         @NotNull String memo) {
        return transfer(account, () -> {
            Account payee = this.api.resolveOrCreatePersonal(player);
            this.api.transfer(new TransferRequest(paid(account), payee.getAccountId(), BigDecimal.valueOf(amount), memo,
                    player, null, PLUGIN_SYSTEM, null));
            return new PaymentResult.Success(account);
        });
    }

    /** A failure forgets the account's id, in case it moved. */
    private @NotNull PaymentResult transfer(@Nullable String account, @NotNull Supplier<PaymentResult> payment) {
        try {
            return payment.get();
        } catch (RuntimeException ex) {
            if (account != null) {
                this.destinations.remove(account);
            }
            return new PaymentResult.Failed(ex.getMessage() != null ? ex.getMessage() : ex.toString());
        }
    }

    /**
     * The account a fee goes to: a government account by that name, else that player's personal
     * account, else Exams' own.
     */
    private int destination(@Nullable String account) {
        if (account == null) {
            return this.systemAccountId;
        }
        Integer found = this.destinations.computeIfAbsent(account, this::lookUp);
        if (found != null) {
            // So that losing it again is warned about again.
            this.unresolved.remove(account);
            return found;
        }
        if (this.unresolved.add(account)) {
            this.logger.warning("Treasury has no government account or player called '" + account
                    + "', so its exam fees go to Exams' own account.");
        }
        return this.systemAccountId;
    }

    /** The account a charge named. A name is from Vault, before the server moved to Treasury. */
    private int paid(@Nullable String account) {
        Matcher id = TREASURY_ACCOUNT.matcher(account == null ? "" : account);
        return id.matches() ? Integer.parseInt(id.group(1)) : destination(account);
    }

    /** @return null when there is no such account; computeIfAbsent then keeps nothing */
    private @Nullable Integer lookUp(@NotNull String account) {
        Account government = this.api.getGovernmentAccountByName(account);
        if (government != null && !government.isArchived()) {
            return government.getAccountId();
        }
        UUID owner = this.api.resolveKnownPlayerUuid(account);
        if (owner != null) {
            return this.api.resolveOrCreatePersonal(owner).getAccountId();
        }
        return null;
    }
}
