package com.minecraftcitiesnetwork.exams.paper.reward;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Logger;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.messaging.MessagingService;
import net.luckperms.api.model.data.NodeMap;
import net.luckperms.api.model.user.User;
import net.luckperms.api.model.user.UserManager;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class LuckPermsRewardGranterTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final RewardPlan NOTHING = new RewardPlan(List.of(), List.of(), List.of(), List.of());

    private final List<String> steps = new ArrayList<>();
    private final CompletableFuture<Void> saving = new CompletableFuture<>();
    private final User user = fake(User.class, (proxy, method, arguments) -> switch (method.getName()) {
        case "getUniqueId" -> PLAYER;
        case "data" -> fake(NodeMap.class, (map, called, with) -> null);
        default -> throw new UnsupportedOperationException(method.toString());
    });
    private Optional<MessagingService> messaging = Optional.of(fake(MessagingService.class, (proxy, method, arguments) -> {
        this.steps.add(method.getName() + " " + ((User) arguments[0]).getUniqueId());
        return null;
    }));

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }

    @SuppressWarnings("unchecked")
    private LuckPermsRewardGranter granter() {
        UserManager users = fake(UserManager.class, (proxy, method, arguments) -> {
            Assertions.assertEquals("modifyUser", method.getName());
            ((Consumer<User>) arguments[1]).accept(this.user);
            return this.saving;
        });
        LuckPerms luckPerms = fake(LuckPerms.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "getUserManager" -> users;
            case "getMessagingService" -> this.messaging;
            default -> throw new UnsupportedOperationException(method.toString());
        });
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return new LuckPermsRewardGranter(luckPerms, logger);
    }

    @Test
    void otherServersAreToldOnceTheRewardsAreSaved() {
        CompletableFuture<Void> granted = granter().grant(PLAYER, NOTHING);
        Assertions.assertEquals(List.of(), this.steps);
        this.saving.complete(null);
        Assertions.assertEquals(List.of("pushUserUpdate " + PLAYER), this.steps);
        Assertions.assertTrue(granted.isDone());
    }

    @Test
    void aServerOnItsOwnHasNobodyToTell() {
        this.messaging = Optional.empty();
        this.saving.complete(null);
        Assertions.assertDoesNotThrow(() -> granter().grant(PLAYER, NOTHING).join());
    }

    @Test
    void rewardsThatWereSavedAreGrantedEvenIfNobodyCanBeTold() {
        this.messaging = Optional.of(fake(MessagingService.class, (proxy, method, arguments) -> {
            throw new IllegalStateException("messaging is down");
        }));
        this.saving.complete(null);
        Assertions.assertDoesNotThrow(() -> granter().grant(PLAYER, NOTHING).join());
    }
}
