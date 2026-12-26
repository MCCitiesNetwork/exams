package com.minecraftcitiesnetwork.exams.paper.economy;

import io.paradaux.treasury.api.TreasuryApi;
import io.paradaux.treasury.model.economy.Account;
import io.paradaux.treasury.model.economy.AccountType;
import io.paradaux.treasury.model.economy.TransferRequest;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TreasuryEconomyProviderTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final int PERSONAL = 1;
    private static final int EXAMS = 2;

    /** Government accounts by name. */
    private final Map<String, Integer> government = new HashMap<>();
    /** Exams' own accounts, by name. */
    private final Map<String, Integer> system = new HashMap<>(Map.of("Exams", EXAMS));
    /** Accounts Treasury made for plugins that paid through Vault, by name. */
    private final Map<String, Integer> madeForVault = new HashMap<>();
    /** Each transfer, as "from > to". */
    private final List<String> transfers = new ArrayList<>();
    private final TreasuryApi api = (TreasuryApi) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {TreasuryApi.class}, (proxy, method, arguments) -> switch (method.getName()) {
                case "resolveOrCreatePersonal" -> account(PERSONAL);
                case "getBalanceByAccountId" -> BigDecimal.valueOf(1000);
                case "getGovernmentAccountByName" -> this.government.containsKey((String) arguments[0])
                        ? account(this.government.get((String) arguments[0])) : null;
                case "getAccountsByTypeAndOwner" -> (TreasuryEconomyProvider.ACCOUNT_OWNER.equals(arguments[1])
                        ? this.system : this.madeForVault).entrySet().stream()
                        .map(entry -> account(entry.getValue(), entry.getKey())).toList();
                case "createAccount" -> {
                    if (this.madeForVault.containsKey((String) arguments[2])) {
                        throw new IllegalStateException("Duplicate entry '" + arguments[2] + "' for key 'uq_one_system_per_plugin'");
                    }
                    this.system.put((String) arguments[2], 10 + this.system.size());
                    yield account(this.system.get((String) arguments[2]), (String) arguments[2]);
                }
                case "resolveKnownPlayerUuid" -> "Notch".equals(arguments[0]) ? PLAYER : null;
                case "transfer" -> {
                    TransferRequest request = (TransferRequest) arguments[0];
                    this.transfers.add(request.fromAccountId() + " > " + request.toAccountId());
                    yield 1L;
                }
                default -> throw new UnsupportedOperationException(method.toString());
            });
    private final TreasuryEconomyProvider provider = new TreasuryEconomyProvider(this.api, "Exams", EXAMS, quiet());

    private static Logger quiet() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    private static Account account(int id) {
        return account(id, "Account " + id);
    }

    private static Account account(int id, String name) {
        return new Account(id, AccountType.GOVERNMENT, PLAYER, name, false, false, false, BigDecimal.ZERO);
    }

    private String charge(String account) {
        return Assertions.assertInstanceOf(PaymentResult.Success.class, this.provider.charge(PLAYER, account, 50, "fee")).account();
    }

    @Test
    void aRefundComesFromTheAccountThatWasPaidEvenIfTheNameNowLeadsElsewhere() {
        String paid = charge("Gov");
        // Staff make the account the exam names after the fee went to Exams' own.
        this.government.put("Gov", 7);
        this.provider.refund(PLAYER, paid, 50, "refund");
        Assertions.assertEquals(List.of("1 > 2", "2 > 1"), this.transfers);

        String paidGov = charge("Gov");
        this.provider.refund(PLAYER, paidGov, 50, "refund");
        Assertions.assertEquals(List.of("1 > 7", "7 > 1"), this.transfers.subList(2, 4));
    }

    @Test
    void afterItsOwnAccountIsChangedFeesGoToTheNewOneAndOldFeesComeBackFromTheOld() {
        String paid = charge(null);
        EconomyProvider changed = this.provider.reloaded("Education");
        Assertions.assertEquals(new PaymentResult.Success("#11"), changed.charge(PLAYER, null, 50, "fee"));
        changed.refund(PLAYER, paid, 50, "refund");
        Assertions.assertEquals(List.of("1 > 2", "1 > 11", "2 > 1"), this.transfers);
    }

    @Test
    void theAccountTreasuryMadeWhenExamsPaidThroughVaultIsUsed() {
        this.system.clear();
        this.madeForVault.put("Exams", 5);
        TreasuryEconomyProvider created = TreasuryEconomyProvider.create(this.api, "Exams", quiet());
        Assertions.assertEquals(new PaymentResult.Success("#5"), created.charge(PLAYER, null, 50, "fee"));
        Assertions.assertEquals(Map.of(), this.system);
    }

    @Test
    void theSameOwnAccountIsNotLookedUpAgain() {
        this.system.clear();
        Assertions.assertEquals(new PaymentResult.Success("#2"), this.provider.reloaded("Exams").charge(PLAYER, null, 50, "fee"));
        Assertions.assertEquals(Map.of(), this.system);
    }

    @Test
    void aReloadFindsAGovernmentAccountMadeSinceAPlayerOfThatNameWasPaid() {
        Assertions.assertEquals("#1", charge("Notch"));
        this.government.put("Notch", 7);
        Assertions.assertEquals(new PaymentResult.Success("#7"), this.provider.reloaded("Exams").charge(PLAYER, "Notch", 50, "fee"));
    }

    @Test
    void aFeePaidThroughVaultBeforeAMoveToTreasuryIsRefundedByName() {
        this.government.put("Gov", 7);
        this.provider.refund(PLAYER, "Gov", 50, "refund");
        this.provider.refund(PLAYER, null, 50, "refund");
        Assertions.assertEquals(List.of("7 > 1", "2 > 1"), this.transfers);
    }
}
