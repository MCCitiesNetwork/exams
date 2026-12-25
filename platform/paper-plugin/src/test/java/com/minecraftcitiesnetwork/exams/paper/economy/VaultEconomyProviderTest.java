package com.minecraftcitiesnetwork.exams.paper.economy;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VaultEconomyProviderTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-4000-8000-000000000001");

    /** Each deposit and withdrawal, as "deposit bank" or "withdraw player". */
    private final List<String> moves = new ArrayList<>();
    private final List<LogRecord> logs = new ArrayList<>();
    /** Answers a move: true for done, false for refused; may throw, as an economy plugin can. */
    private Function<String, Boolean> answer = move -> true;
    /** What the server has registered with Vault now, or null. */
    private Economy registered;
    private VaultEconomyProvider provider;

    @BeforeEach
    void setUp() {
        Economy economy = economy("");
        // The player is passed on as null: the stand-in only has to tell them from a named account.
        ServicesManager services = (ServicesManager) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ServicesManager.class}, (proxy, method, arguments) -> this.registered == null ? null
                        : new RegisteredServiceProvider<>(Economy.class, this.registered, ServicePriority.Normal, null));
        Server server = (Server) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Server.class},
                (proxy, method, arguments) -> method.getName().equals("getServicesManager") ? services : null);
        Logger logger = Logger.getAnonymousLogger();
        logger.setFilter(record -> {
            this.logs.add(record);
            return false;
        });
        this.provider = new VaultEconomyProvider(economy, server, logger);
    }

    /** @param name goes before each of its moves, to tell one economy from another */
    private Economy economy(String name) {
        return (Economy) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Economy.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "has" -> true;
                    case "getName" -> "economy";
                    case "depositPlayer" -> move(name + "deposit ", arguments);
                    case "withdrawPlayer" -> move(name + "withdraw ", arguments);
                    default -> throw new UnsupportedOperationException(method.toString());
                });
    }

    private EconomyResponse move(String kind, Object[] arguments) {
        String move = kind + (arguments[0] == null ? "player" : arguments[0]);
        this.moves.add(move);
        boolean done = this.answer.apply(move);
        return new EconomyResponse((double) arguments[1], 0,
                done ? EconomyResponse.ResponseType.SUCCESS : EconomyResponse.ResponseType.FAILURE, done ? null : "refused");
    }

    private static boolean broken() {
        throw new IllegalStateException("the economy broke");
    }

    @Test
    void aFeeGoesFromThePlayerToTheAccountAndNamesIt() {
        Assertions.assertEquals(new PaymentResult.Success("bank"), this.provider.charge(PLAYER, "bank", 50, "fee"));
        Assertions.assertEquals(List.of("withdraw player", "deposit bank"), this.moves);
        Assertions.assertEquals(new PaymentResult.Success(null), this.provider.charge(PLAYER, null, 50, "fee"));
    }

    @Test
    void aFeeTheAccountRefusesIsStillPaidAndNamesNoAccount() {
        this.answer = move -> !move.equals("deposit bank");
        Assertions.assertEquals(new PaymentResult.Success(null), this.provider.charge(PLAYER, "bank", 50, "fee"));
        Assertions.assertEquals(List.of("withdraw player", "deposit bank"), this.moves);
    }

    @Test
    void anAccountThatRefusesIsWarnedAboutOnceUntilItTakesAFeeAgain() {
        this.answer = move -> !move.equals("deposit bank");
        this.provider.charge(PLAYER, "bank", 50, "fee");
        this.provider.charge(PLAYER, "bank", 50, "fee");
        Assertions.assertEquals(1, this.logs.size());
        Assertions.assertEquals(Level.WARNING, this.logs.getFirst().getLevel());
        Assertions.assertTrue(this.logs.getFirst().getMessage().contains("bank"), this.logs.getFirst().getMessage());

        this.answer = move -> true;
        this.provider.charge(PLAYER, "bank", 50, "fee");
        this.answer = move -> !move.equals("deposit bank");
        this.provider.charge(PLAYER, "bank", 50, "fee");
        Assertions.assertEquals(2, this.logs.size());
    }

    @Test
    void aFeeTheEconomyThrowsOnGoesBackToThePlayer() {
        this.answer = move -> !move.equals("deposit bank") || broken();
        Assertions.assertInstanceOf(PaymentResult.Failed.class, this.provider.charge(PLAYER, "bank", 50, "fee"));
        Assertions.assertEquals(List.of("withdraw player", "deposit bank", "deposit player"), this.moves);
        Assertions.assertEquals(List.of(), this.logs);
    }

    @Test
    void aReloadPaysThroughTheEconomyRegisteredNow() {
        this.registered = economy("new ");
        this.provider.reloaded("Exams").charge(PLAYER, null, 50, "fee");
        Assertions.assertEquals(List.of("new withdraw player"), this.moves);
    }

    @Test
    void aReloadWithNoEconomyRegisteredKeepsTheOneItHadAndWarns() {
        this.provider.reloaded("Exams").charge(PLAYER, null, 50, "fee");
        Assertions.assertEquals(List.of("withdraw player"), this.moves);
        Assertions.assertEquals(Level.WARNING, this.logs.getFirst().getLevel());
    }

    @Test
    void aFeeThatCannotGoBackIsLoggedWithThePlayerAndTheAmount() {
        for (Function<String, Boolean> answer : List.<Function<String, Boolean>>of(
                move -> !move.equals("deposit player") && (!move.equals("deposit bank") || broken()),
                move -> !move.startsWith("deposit") || broken())) {
            this.logs.clear();
            this.answer = answer;
            Assertions.assertInstanceOf(PaymentResult.Failed.class, this.provider.charge(PLAYER, "bank", 50, "Exam fee: driver"));
            Assertions.assertEquals(1, this.logs.size());
            Assertions.assertEquals(Level.SEVERE, this.logs.getFirst().getLevel());
            String line = this.logs.getFirst().getMessage();
            Assertions.assertTrue(line.contains(PLAYER.toString()) && line.contains("50") && line.contains("driver"), line);
        }
    }

    @Test
    void aRefundThePlayerCannotTakeGoesBackToTheAccountOrIsLogged() {
        this.answer = move -> !move.equals("deposit player") || broken();
        Assertions.assertInstanceOf(PaymentResult.Failed.class, this.provider.refund(PLAYER, "bank", 50, "refund"));
        Assertions.assertEquals(List.of("withdraw bank", "deposit player", "deposit bank"), this.moves);
        Assertions.assertEquals(List.of(), this.logs);

        this.answer = move -> !move.startsWith("deposit");
        this.provider.refund(PLAYER, "bank", 50, "refund");
        Assertions.assertTrue(this.logs.getFirst().getMessage().contains("bank"), this.logs.getFirst().getMessage());
    }

    @Test
    void aFeePaidThroughTreasuryIsGivenBackWithoutAskingVaultForItsAccount() {
        Assertions.assertEquals(new PaymentResult.Success(null), this.provider.refund(PLAYER, "#12", 50, "refund"));
        Assertions.assertEquals(List.of("deposit player"), this.moves);
        Assertions.assertEquals(Level.WARNING, this.logs.getFirst().getLevel());
        Assertions.assertTrue(this.logs.getFirst().getMessage().contains("#12"), this.logs.getFirst().getMessage());
    }

    @Test
    void anEconomyBuiltAgainstAnotherVaultStillGivesTheFeeBack() {
        this.answer = move -> {
            if (move.equals("deposit bank")) {
                throw new AbstractMethodError("depositPlayer");
            }
            return true;
        };
        Assertions.assertInstanceOf(PaymentResult.Failed.class, this.provider.charge(PLAYER, "bank", 50, "fee"));
        Assertions.assertEquals("deposit player", this.moves.getLast());
    }
}
