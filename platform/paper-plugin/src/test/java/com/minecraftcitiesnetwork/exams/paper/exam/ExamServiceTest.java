package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.exam.AttemptFactory;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.ExamFingerprint;
import com.minecraftcitiesnetwork.exams.core.exam.Question;
import com.minecraftcitiesnetwork.exams.core.exam.Rewards;
import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import com.minecraftcitiesnetwork.exams.paper.UnfinishedWork;
import com.minecraftcitiesnetwork.exams.paper.config.ExamsSettings;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyCalls;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyProvider;
import com.minecraftcitiesnetwork.exams.paper.economy.PaymentResult;
import com.minecraftcitiesnetwork.exams.paper.history.AttemptStore;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import com.minecraftcitiesnetwork.exams.paper.reward.RewardGranter;
import com.minecraftcitiesnetwork.exams.paper.reward.RewardPlan;
import com.minecraftcitiesnetwork.exams.paper.screen.AnswerHandler;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExamServiceTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final Instant T0 = Instant.parse("2026-12-21T12:00:00Z");

    // ---- fakes ----

    private static final class FakePlayers implements ExamPlayers {
        final Set<UUID> online = new HashSet<>(Set.of(PLAYER));
        final Set<String> permissions = new HashSet<>();
        final List<Component> requirementFailures = new ArrayList<>();
        final List<String> sent = new ArrayList<>();
        final List<Integer> shownQuestions = new ArrayList<>();
        final List<String> commands = new ArrayList<>();
        int closed;

        @Override
        public boolean online(@NotNull UUID player) {
            return this.online.contains(player);
        }

        @Override
        public void send(@NotNull UUID player, @NotNull Component message) {
            this.sent.add(TestMessages.text(message));
        }

        @Override
        public boolean hasPermission(@NotNull UUID player, @NotNull String node) {
            return this.permissions.contains(node);
        }

        @Override
        public @NotNull List<Component> requirementFailures(@NotNull UUID player, @NotNull List<Requirement> requirements) {
            return this.requirementFailures;
        }

        @Override
        public void show(@NotNull UUID player, @NotNull Attempt attempt, @NotNull Instant now, @NotNull AnswerHandler answers) {
            this.shownQuestions.add(attempt.questionIndex());
        }

        @Override
        public void closeScreen(@NotNull UUID player) {
            this.closed++;
            this.sent.add("(screen closed)");
        }

        @Override
        public void runCommands(@NotNull UUID player, @NotNull List<String> commands) {
            this.commands.addAll(commands);
        }
    }

    private static final class FakeEvents implements ExamEvents {
        boolean cancelCommence;
        final List<AttemptOutcome> concluded = new ArrayList<>();

        @Override
        public boolean commence(@NotNull Attempt attempt) {
            return !this.cancelCommence;
        }

        @Override
        public void conclude(@NotNull ExamAttempt attempt, @NotNull AttemptOutcome outcome) {
            this.concluded.add(outcome);
        }
    }

    /** What would be in the OpenAttempt table, and every write in order. */
    private static final class RecordingSaves implements SavedAttempts {
        final Map<UUID, SavedAttempt> rows = new HashMap<>();
        final List<String> writes = new ArrayList<>();

        @Override
        public void save(@NotNull SavedAttempt attempt) {
            this.rows.put(attempt.playerId(), attempt);
            this.writes.add("save " + attempt.examId() + " " + attempt.questionIndex());
        }

        @Override
        public void delete(@NotNull UUID player) {
            this.rows.remove(player);
            this.writes.add("delete");
        }
    }

    private static final class ManualDelays implements Delays {
        record Task(Duration delay, Runnable task, boolean[] cancelled) {
        }

        final List<Task> tasks = new ArrayList<>();

        @Override
        public @NotNull Scheduled schedule(@NotNull Duration delay, @NotNull Runnable task) {
            boolean[] cancelled = {false};
            this.tasks.add(new Task(delay, task, cancelled));
            return () -> cancelled[0] = true;
        }

        /** Runs every task scheduled so far and not cancelled, as Bukkit's main thread scheduler does. */
        void fireAll() {
            new ArrayList<>(this.tasks).stream().filter(task -> !task.cancelled()[0]).forEach(task -> task.task().run());
        }

        long live() {
            return this.tasks.stream().filter(task -> !task.cancelled()[0]).count();
        }
    }

    private static final class FakeEconomy implements EconomyProvider {
        boolean blocking;
        final Deque<PaymentResult> chargeResults = new ArrayDeque<>();
        final Deque<PaymentResult> refundResults = new ArrayDeque<>();
        final List<String> calls = new ArrayList<>();

        @Override
        public @NotNull String name() {
            return "fake";
        }

        @Override
        public @NotNull EconomyProvider reloaded(@NotNull String ownAccount) {
            return this;
        }

        @Override
        public boolean blocking() {
            return this.blocking;
        }

        @Override
        public @NotNull PaymentResult charge(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo) {
            this.calls.add("charge " + account + " " + amount);
            return this.chargeResults.isEmpty() ? new PaymentResult.Success(account) : this.chargeResults.removeFirst();
        }

        @Override
        public @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo) {
            this.calls.add("refund " + account + " " + amount);
            return this.refundResults.isEmpty() ? new PaymentResult.Success(account) : this.refundResults.removeFirst();
        }
    }

    private static final class FakeRewards implements RewardGranter {
        final List<RewardPlan> plans = new ArrayList<>();
        CompletableFuture<Void> next = CompletableFuture.completedFuture(null);

        @Override
        public @NotNull CompletableFuture<Void> grant(@NotNull UUID player, @NotNull RewardPlan plan) {
            this.plans.add(plan);
            return this.next;
        }
    }

    private static final class Store implements AttemptStore {
        final List<AttemptRecord> rows = new ArrayList<>();

        @Override
        public @NotNull List<AttemptRecord> byPlayer(@NotNull UUID player, int limit) {
            return List.copyOf(this.rows);
        }

        @Override
        public @NotNull PlayerRecord recordOf(@NotNull UUID player) {
            return PlayerRecord.of(this.rows);
        }

        @Override
        public void insert(@NotNull AttemptRecord attempt) {
            this.rows.add(attempt);
        }
    }

    private final FakePlayers players = new FakePlayers();
    private final FakeEvents events = new FakeEvents();
    private final ManualDelays delays = new ManualDelays();
    private final FakeEconomy economy = new FakeEconomy();
    private final FakeRewards rewards = new FakeRewards();
    private final Store store = new Store();
    private final RecordingSaves saves = new RecordingSaves();
    private Logger logger;
    private final List<Runnable> pendingIo = new ArrayList<>();
    private final AtomicReference<Instant> now = new AtomicReference<>(T0);
    private final Map<String, ExamDefinition> exams = new HashMap<>();
    private final AtomicReference<ExamsSettings> settings = new AtomicReference<>(new ExamsSettings(5, 0, 60, "Exams"));
    private final List<LogRecord> logs = new ArrayList<>();
    private final HistoryService history = new HistoryService(this.store, Runnable::run, task -> { }, Runnable::run, message -> { });
    private ExamService service;

    @BeforeEach
    void setUp() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                ExamServiceTest.this.logs.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        this.logger = logger;
        this.service = newService();
        this.history.load(PLAYER);
        exam(builder());
    }

    /** A service as a fresh start of the plugin makes it: nothing open, the same database. */
    private ExamService newService() {
        return newService(this.pendingIo::add, new UnfinishedWork(Runnable::run));
    }

    private ExamService newService(Executor io, UnfinishedWork unfinished) {
        return new ExamService(() -> this.exams, this.settings::get, TestMessages.shipped(), this.players,
                this.events, this.delays, () -> this.economy, new EconomyCalls(io, unfinished), this.rewards,
                this.history, new AttemptFactory(new Random(1)), this.saves, unfinished, this.now::get, this.logger);
    }

    private void runIo() {
        while (!this.pendingIo.isEmpty()) {
            this.pendingIo.removeFirst().run();
        }
    }

    // ---- exam fixtures: two questions, the right answer is always A ----

    private static final class Builder {
        String id = "driver";
        String firstPrompt = "Q1";
        double cost = 50;
        List<String> need = List.of();
        boolean refundOnCancel;
        long cooldown;
        long timeLimit;
        List<String> take = List.of("take %player_name%");
        List<String> pass = List.of("pass %player_name%");

        ExamDefinition build() {
            List<Question> questions = List.of(
                    new Question(this.firstPrompt, List.of("right", "wrong"), 0, false),
                    new Question("Q2", List.of("right", "wrong"), 0, false));
            return new ExamDefinition(this.id, "Driving", this.cost, 100, this.need, List.of(), this.refundOnCancel, "GovEducation",
                    0, false, this.cooldown, this.timeLimit, Rewards.EMPTY, this.take, this.pass, questions);
        }
    }

    private static Builder builder() {
        return new Builder();
    }

    private void exam(Builder builder) {
        ExamDefinition exam = builder.build();
        this.exams.put(exam.id(), exam);
    }

    private ExamService.StartResult start() {
        return this.service.start(PLAYER, "driver").join();
    }

    private void answerAll(int answer) {
        this.service.answer(PLAYER, 0, answer);
        this.service.answer(PLAYER, 1, answer);
    }

    private List<AttemptOutcome> recorded() {
        return this.store.rows.stream().map(AttemptRecord::outcome).toList();
    }

    // ---- starting ----

    @Test
    void startingChargesTheExamsAccountRunsTakeCommandsAndShowsTheFirstQuestion() {
        Assertions.assertEquals(ExamService.StartResult.STARTED, start());
        Assertions.assertEquals(List.of("charge GovEducation 50.0"), this.economy.calls);
        Assertions.assertEquals(List.of("take %player_name%"), this.players.commands);
        Assertions.assertEquals(List.of(0), this.players.shownQuestions);
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isPresent());
    }

    @Test
    void aFreeExamMakesNoEconomyCall() {
        Builder free = builder();
        free.cost = 0.004;
        exam(free);
        Assertions.assertEquals(ExamService.StartResult.STARTED, start());
        Assertions.assertEquals(List.of(), this.economy.calls);
    }

    @Test
    void anUnknownExamIsRefused() {
        Assertions.assertEquals(ExamService.StartResult.UNKNOWN_EXAM, this.service.start(PLAYER, "nope").join());
    }

    @Test
    void clickingTheSameExamAgainShowsTheQuestionAgain() {
        start();
        Assertions.assertEquals(ExamService.StartResult.SHOWN_AGAIN, start());
        Assertions.assertEquals(List.of(0, 0), this.players.shownQuestions);
        Assertions.assertEquals(1, this.economy.calls.size());
    }

    @Test
    void anotherExamIsRefusedWhileOneIsOpen() {
        start();
        Builder other = builder();
        other.id = "pilot";
        exam(other);
        Assertions.assertEquals(ExamService.StartResult.ALREADY_TAKING, this.service.start(PLAYER, "pilot").join());
    }

    @Test
    void recordsThatHaveNotLoadedRefuse() {
        this.history.forget(PLAYER);
        Assertions.assertEquals(ExamService.StartResult.RECORDS_LOADING, start());
        // The click asked for them again, so a load that failed at join does not shut the player out.
        runIo();
        Assertions.assertEquals(ExamService.StartResult.STARTED, start());
    }

    @Test
    void prerequisitesCountFromTheRecordOrTheExamPermission() {
        Builder pilot = builder();
        pilot.id = "pilot";
        pilot.need = List.of("driver");
        exam(pilot);
        Assertions.assertEquals(ExamService.StartResult.MISSING_PREREQUISITES,
                this.service.start(PLAYER, "pilot").join());

        this.players.permissions.add("exams.exam.driver");
        Assertions.assertEquals(ExamService.StartResult.STARTED, this.service.start(PLAYER, "pilot").join());
        this.service.cancel(PLAYER);
        this.players.permissions.clear();

        start();
        answerAll(0);
        Assertions.assertEquals(ExamService.StartResult.STARTED, this.service.start(PLAYER, "pilot").join());
    }

    @Test
    void failedRequirementsSendEachMessageAndRefuse() {
        this.players.requirementFailures.add(Component.text("too new"));
        this.players.requirementFailures.add(Component.text("too poor"));
        Assertions.assertEquals(ExamService.StartResult.REQUIREMENTS_NOT_MET, start());
        Assertions.assertTrue(this.players.sent.containsAll(List.of("too new", "too poor")));
        Assertions.assertEquals(List.of(), this.economy.calls);
    }

    @Test
    void notEnoughMoneyRefusesAndTheNextClickTriesAgain() {
        this.economy.chargeResults.add(new PaymentResult.InsufficientFunds());
        Assertions.assertEquals(ExamService.StartResult.INSUFFICIENT_FUNDS, start());
        Assertions.assertEquals(ExamService.StartResult.STARTED, start());
    }

    @Test
    void aFailedPaymentRefusesAndClearsTheGuard() {
        this.economy.chargeResults.add(new PaymentResult.Failed("down"));
        Assertions.assertEquals(ExamService.StartResult.PAYMENT_FAILED, start());
        Assertions.assertEquals(ExamService.StartResult.STARTED, start());
    }

    @Test
    void aSecondClickWhileThePaymentIsInFlightIsRefused() {
        this.economy.blocking = true;
        CompletableFuture<ExamService.StartResult> first = this.service.start(PLAYER, "driver");
        Assertions.assertEquals(ExamService.StartResult.PAYMENT_PENDING, this.service.start(PLAYER, "driver").join());
        runIo();
        Assertions.assertEquals(ExamService.StartResult.STARTED, first.join());
        Assertions.assertEquals(1, this.economy.calls.size());
    }

    @Test
    void aPlayerWhoLeftDuringThePaymentIsRefunded() {
        this.economy.blocking = true;
        CompletableFuture<ExamService.StartResult> result = this.service.start(PLAYER, "driver");
        this.players.online.clear();
        runIo();
        runIo();
        Assertions.assertEquals(ExamService.StartResult.PLAYER_LEFT, result.join());
        Assertions.assertEquals(List.of("charge GovEducation 50.0", "refund GovEducation 50.0"), this.economy.calls);
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isEmpty());
    }

    @Test
    void aRefundComesFromTheAccountTheEconomySaysItPaid() {
        this.economy.chargeResults.add(new PaymentResult.Success("#2"));
        Builder refunding = builder();
        refunding.refundOnCancel = true;
        exam(refunding);
        start();
        Assertions.assertEquals("#2", this.saves.rows.get(PLAYER).feeAccount());
        this.service.cancel(PLAYER);
        Assertions.assertEquals("refund #2 50.0", this.economy.calls.getLast());
    }

    /** The server stops while {@code body}'s work runs elsewhere: its scheduler no longer takes the plugin's tasks. */
    private void stopWhileRunning(Consumer<ExamService> body) {
        try (ExecutorService io = Executors.newSingleThreadExecutor()) {
            UnfinishedWork unfinished = new UnfinishedWork(task -> {
                throw new IllegalPluginAccessException("disabled");
            });
            ExamService stopping = newService(io, unfinished);
            body.accept(stopping);
            stopping.suspendAll();
            Assertions.assertEquals(List.of(), unfinished.finish(Duration.ofSeconds(10)));
        }
    }

    @Test
    void aFeePaidAsTheServerStopsIsRefunded() {
        this.economy.blocking = true;
        AtomicReference<CompletableFuture<ExamService.StartResult>> result = new AtomicReference<>();
        stopWhileRunning(stopping -> result.set(stopping.start(PLAYER, "driver")));
        Assertions.assertEquals(ExamService.StartResult.SERVER_STOPPING, result.get().join());
        Assertions.assertEquals(List.of("charge GovEducation 50.0", "refund GovEducation 50.0"), this.economy.calls);
        Assertions.assertEquals(List.of("EXAMS » Your $50.00 fee was refunded."), this.players.sent);
        Assertions.assertTrue(this.saves.rows.isEmpty());
    }

    @Test
    void passCommandsWaitingForTheRewardsRunBeforeTheServerStops() {
        this.rewards.next = CompletableFuture.runAsync(() -> { }, CompletableFuture.delayedExecutor(50, TimeUnit.MILLISECONDS));
        stopWhileRunning(stopping -> {
            stopping.start(PLAYER, "driver");
            stopping.answer(PLAYER, 0, 0);
            stopping.answer(PLAYER, 1, 0);
            Assertions.assertFalse(this.players.commands.contains("pass %player_name%"));
        });
        Assertions.assertTrue(this.players.commands.contains("pass %player_name%"));
    }

    @Test
    void aCancelledCommenceEventRefundsAndSaysSo() {
        this.events.cancelCommence = true;
        Assertions.assertEquals(ExamService.StartResult.CANCELLED_BY_PLUGIN, start());
        Assertions.assertEquals("EXAMS » Your $50.00 fee was refunded.", this.players.sent.getLast());
        Assertions.assertEquals(List.of("charge GovEducation 50.0", "refund GovEducation 50.0"), this.economy.calls);
        Assertions.assertEquals(List.of(), this.players.commands);
    }

    @Test
    void aFailedRefundIsLoggedAsSevere() {
        this.events.cancelCommence = true;
        this.economy.refundResults.add(new PaymentResult.Failed("down"));
        start();
        Assertions.assertEquals("EXAMS » The refund did not go through. Please tell staff.", this.players.sent.getLast());
        Assertions.assertTrue(this.logs.stream().anyMatch(log -> log.getLevel() == Level.SEVERE
                && log.getMessage().contains(PLAYER.toString()) && log.getMessage().contains("50")), this.logs.toString());
    }

    @Test
    void theDefinitionFromTheClickIsUsedEvenIfAReloadLandsDuringPayment() {
        this.economy.blocking = true;
        CompletableFuture<ExamService.StartResult> result = this.service.start(PLAYER, "driver");
        this.exams.clear();
        runIo();
        Assertions.assertEquals(ExamService.StartResult.STARTED, result.join());
        Assertions.assertEquals("driver", this.service.attemptOf(PLAYER).orElseThrow().examId());
    }

    // ---- answering and concluding ----

    @Test
    void passingRecordsGrantsRewardsAndOnlyThenRunsPassCommands() {
        CompletableFuture<Void> granting = new CompletableFuture<>();
        this.rewards.next = granting;
        start();
        this.service.answer(PLAYER, 0, 0);
        Assertions.assertEquals(List.of(0, 1), this.players.shownQuestions);
        this.service.answer(PLAYER, 1, 0);
        Assertions.assertEquals(List.of(AttemptOutcome.PASSED), recorded());
        Assertions.assertEquals(List.of(AttemptOutcome.PASSED), this.events.concluded);
        Assertions.assertEquals(List.of("exams.exam.driver"), this.rewards.plans.getFirst().permissions());
        Assertions.assertFalse(this.players.commands.contains("pass %player_name%"));
        granting.complete(null);
        Assertions.assertTrue(this.players.commands.contains("pass %player_name%"));
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isEmpty());
    }

    @Test
    void passCommandsStillRunWhenRewardsFail() {
        this.rewards.next = CompletableFuture.failedFuture(new IllegalStateException("LuckPerms down"));
        start();
        answerAll(0);
        Assertions.assertTrue(this.players.commands.contains("pass %player_name%"));
        Assertions.assertTrue(this.logs.stream().anyMatch(log -> log.getLevel() == Level.SEVERE));
    }

    @Test
    void failingRecordsAFailGrantsNothingAndStartsTheCooldown() {
        Builder cooling = builder();
        cooling.cooldown = 3600;
        exam(cooling);
        start();
        answerAll(1);
        Assertions.assertEquals(List.of(AttemptOutcome.FAILED), recorded());
        Assertions.assertEquals(List.of(), this.rewards.plans);
        Assertions.assertEquals(ExamService.StartResult.COOLDOWN, start());
        this.now.set(T0.plusSeconds(3601));
        Assertions.assertEquals(ExamService.StartResult.STARTED, start());
    }

    @Test
    void aStaleAnswerIsIgnored() {
        start();
        this.service.answer(PLAYER, 0, 0);
        this.service.answer(PLAYER, 0, 1);
        Assertions.assertEquals(1, this.service.attemptOf(PLAYER).orElseThrow().questionIndex());
    }

    @Test
    void anAnswerWithNoExamOpenSaysSo() {
        this.service.answer(PLAYER, 0, 0);
        Assertions.assertEquals(1, this.players.sent.size());
    }

    // ---- time limits ----

    @Test
    void runningOutOfTimeRecordsTimedOut() {
        Builder timed = builder();
        timed.timeLimit = 60;
        exam(timed);
        start();
        Assertions.assertEquals(Duration.ofSeconds(60), this.delays.tasks.getFirst().delay());
        this.players.sent.clear();
        this.delays.fireAll();
        Assertions.assertEquals(List.of(AttemptOutcome.TIMED_OUT), recorded());
        // First, so the score is not hidden behind a question that can no longer be answered.
        Assertions.assertEquals("(screen closed)", this.players.sent.getFirst());
        Assertions.assertEquals(1, this.players.closed);
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isEmpty());
    }

    @Test
    void anAnswerAfterTheDeadlineTimesOutEvenBeforeTheTimerRuns() {
        Builder timed = builder();
        timed.timeLimit = 60;
        exam(timed);
        start();
        this.now.set(T0.plusSeconds(61));
        this.service.answer(PLAYER, 0, 0);
        Assertions.assertEquals(List.of(AttemptOutcome.TIMED_OUT), recorded());
    }

    @Test
    void anOldAttemptsTimerDoesNotEndANewAttempt() {
        Builder timed = builder();
        timed.timeLimit = 60;
        exam(timed);
        start();
        this.service.cancel(PLAYER);
        start();
        this.delays.tasks.getFirst().task().run();
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isPresent());
        Assertions.assertEquals(List.of(AttemptOutcome.CANCELLED), recorded());
    }

    @Test
    void anAttemptIsConcludedOnce() {
        Builder timed = builder();
        timed.timeLimit = 60;
        exam(timed);
        start();
        answerAll(0);
        this.delays.fireAll();
        this.service.suspendAll();
        Assertions.assertEquals(List.of(AttemptOutcome.PASSED), recorded());
        Assertions.assertEquals(0, this.delays.live());
        // Ended, so a stop has nothing left to save.
        Assertions.assertTrue(this.saves.rows.isEmpty());
    }

    // ---- cancelling, leaving, stopping ----

    @Test
    void cancellingRefundsWhenTheExamSaysSo() {
        Builder refunding = builder();
        refunding.refundOnCancel = true;
        exam(refunding);
        start();
        this.service.cancel(PLAYER);
        Assertions.assertEquals(List.of(AttemptOutcome.CANCELLED), recorded());
        Assertions.assertEquals("refund GovEducation 50.0", this.economy.calls.getLast());
    }

    @Test
    void cancellingAfterTheTimeLimitIsATimeoutAndRefundsNothing() {
        Builder refunding = builder();
        refunding.refundOnCancel = true;
        refunding.timeLimit = 60;
        exam(refunding);
        start();
        // The timer counts ticks, so on a slow server it is still to come.
        this.now.set(T0.plusSeconds(61));
        this.service.cancel(PLAYER);
        Assertions.assertEquals(List.of(AttemptOutcome.TIMED_OUT), recorded());
        Assertions.assertEquals(List.of("charge GovEducation 50.0"), this.economy.calls);
    }

    @Test
    void cancellingKeepsTheFeeByDefault() {
        start();
        this.service.cancel(PLAYER);
        Assertions.assertEquals(List.of("charge GovEducation 50.0"), this.economy.calls);
    }

    @Test
    void quittingWithNoGraceAbandonsAtOnce() {
        start();
        this.players.online.clear();
        this.service.quit(PLAYER);
        Assertions.assertEquals(List.of(AttemptOutcome.ABANDONED), recorded());
        Assertions.assertEquals(List.of("charge GovEducation 50.0"), this.economy.calls);
    }

    @Test
    void aPlayerWhoRejoinsWithinTheGraceKeepsTheAttempt() {
        this.settings.set(new ExamsSettings(5, 60, 60, "Exams"));
        start();
        this.players.online.clear();
        this.service.quit(PLAYER);
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isPresent());
        this.players.online.add(PLAYER);
        this.service.join(PLAYER);
        this.delays.fireAll();
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isPresent());
        Assertions.assertEquals(List.of(0, 0), this.players.shownQuestions);
    }

    @Test
    void aPlayerStillAwayWhenTheGraceEndsAbandons() {
        this.settings.set(new ExamsSettings(5, 60, 60, "Exams"));
        start();
        this.players.online.clear();
        this.service.quit(PLAYER);
        this.delays.fireAll();
        Assertions.assertEquals(List.of(AttemptOutcome.ABANDONED), recorded());
    }

    /** Leaves with 60 seconds of grace, and {@code away} seconds pass on a server that does not tick. */
    private void leaveWhilePaused(long away) {
        this.settings.set(new ExamsSettings(5, 60, 60, "Exams"));
        start();
        this.players.online.clear();
        this.service.quit(PLAYER);
        this.now.set(T0.plusSeconds(away));
    }

    @Test
    void aPlayerBackAfterTheGraceTimeHasAbandonedEvenIfTheTimerNeverRan() {
        leaveWhilePaused(60);
        this.players.online.add(PLAYER);
        this.service.join(PLAYER);
        Assertions.assertEquals(List.of(AttemptOutcome.ABANDONED), recorded());
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isEmpty());
        Assertions.assertEquals(0, this.delays.live());
    }

    @Test
    void anExamWhoseTimeRanOutBeforeTheGraceTimeTimedOutEvenIfNoTimerRan() {
        Builder timed = builder();
        timed.timeLimit = 30;
        exam(timed);
        leaveWhilePaused(61);
        this.service.join(PLAYER);
        Assertions.assertEquals(List.of(AttemptOutcome.TIMED_OUT), recorded());
    }

    @Test
    void aStopEndsAnAttemptWhoseGraceTimeIsOver() {
        leaveWhilePaused(61);
        this.service.suspendAll();
        Assertions.assertEquals(List.of(AttemptOutcome.ABANDONED), recorded());
        Assertions.assertTrue(this.saves.rows.isEmpty());
    }

    @Test
    void onlyTheLatestGraceTimerCanAct() {
        this.settings.set(new ExamsSettings(5, 60, 60, "Exams"));
        start();
        this.players.online.clear();
        this.service.quit(PLAYER);
        this.service.quit(PLAYER);
        Assertions.assertEquals(1, this.delays.live());
        this.delays.fireAll();
        Assertions.assertEquals(List.of(AttemptOutcome.ABANDONED), recorded());
    }

    // ---- saving, and carrying on after a restart ----

    @Test
    void startingSavesTheAttemptAndEachAnswerSavesItAgain() {
        start();
        SavedAttempt saved = this.saves.rows.get(PLAYER);
        Assertions.assertEquals(0, saved.questionIndex());
        Assertions.assertEquals(50, saved.fee());
        Assertions.assertEquals("GovEducation", saved.feeAccount());
        Assertions.assertEquals(ExamFingerprint.of(this.exams.get("driver")), saved.fingerprint());
        this.service.answer(PLAYER, 0, 0);
        Assertions.assertEquals(List.of("save driver 0", "save driver 1"), this.saves.writes);
        Assertions.assertEquals(1, this.saves.rows.get(PLAYER).correctAnswers());
    }

    @Test
    void everyEndingDeletesTheSavedAttempt() {
        start();
        answerAll(0);
        Assertions.assertEquals("delete", this.saves.writes.getLast());
        start();
        this.service.cancel(PLAYER);
        Assertions.assertEquals("delete", this.saves.writes.getLast());
        start();
        this.service.quit(PLAYER);
        Assertions.assertEquals("delete", this.saves.writes.getLast());
        Assertions.assertTrue(this.saves.rows.isEmpty());
    }

    @Test
    void stoppingSavesOpenAttemptsWithTheirTimeLeftAndEndsNone() {
        Builder timed = builder();
        timed.timeLimit = 120;
        exam(timed);
        start();
        this.service.answer(PLAYER, 0, 0);
        this.now.set(T0.plusSeconds(30));

        this.service.suspendAll();

        SavedAttempt saved = this.saves.rows.get(PLAYER);
        Assertions.assertEquals(1, saved.questionIndex());
        Assertions.assertEquals(Duration.ofSeconds(90), saved.timeLeft());
        Assertions.assertEquals(List.of(), recorded());
        Assertions.assertEquals(List.of(), this.events.concluded);
        Assertions.assertEquals(0, this.delays.live());
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isEmpty());
    }

    @Test
    void aPlayerAwayInTheirGraceTimeWhenTheServerStopsIsSavedToo() {
        this.settings.set(new ExamsSettings(5, 300, 60, "Exams"));
        start();
        this.players.online.remove(PLAYER);
        this.service.quit(PLAYER);
        this.service.suspendAll();
        Assertions.assertEquals(0, this.saves.rows.get(PLAYER).questionIndex());
        Assertions.assertEquals(List.of(), recorded());
    }

    /** Starts the exam, answers its first question right, stops the server and starts it again. */
    private ExamService restartedAfterOneAnswer() {
        start();
        this.service.answer(PLAYER, 0, 0);
        this.service.suspendAll();
        this.players.online.remove(PLAYER);
        this.players.sent.clear();
        this.players.shownQuestions.clear();
        this.economy.calls.clear();
        ExamService restarted = newService();
        restarted.restore(List.copyOf(this.saves.rows.values()));
        return restarted;
    }

    @Test
    void aSavedAttemptWaitsForItsPlayerAndCarriesOnWhereTheyWere() {
        ExamService restarted = restartedAfterOneAnswer();
        // Days later: a saved attempt does not expire.
        this.now.set(T0.plus(Duration.ofDays(3)));
        Assertions.assertTrue(restarted.attemptOf(PLAYER).isEmpty());
        this.players.online.add(PLAYER);

        restarted.join(PLAYER);

        Assertions.assertEquals(1, restarted.attemptOf(PLAYER).orElseThrow().questionIndex());
        Assertions.assertEquals(List.of(1), this.players.shownQuestions);
        Assertions.assertTrue(this.players.sent.contains(
                "EXAMS » The server restarted during Driving. Carrying on at question 2 of 2."), this.players.sent.toString());
        Assertions.assertEquals(List.of(), this.economy.calls);
        restarted.answer(PLAYER, 1, 0);
        // The answer from before the restart still counts.
        Assertions.assertEquals(List.of(AttemptOutcome.PASSED), recorded());
        Assertions.assertTrue(this.saves.rows.isEmpty());
    }

    @Test
    void theTimeLimitIsPausedWhileTheServerIsDown() {
        Builder timed = builder();
        timed.timeLimit = 120;
        exam(timed);
        start();
        this.now.set(T0.plusSeconds(30));
        this.service.suspendAll();
        ExamService restarted = newService();
        restarted.restore(List.copyOf(this.saves.rows.values()));
        this.delays.tasks.clear();
        this.now.set(T0.plus(Duration.ofHours(2)));

        restarted.join(PLAYER);

        Assertions.assertEquals(Duration.ofSeconds(90), this.delays.tasks.getFirst().delay());
        Assertions.assertEquals(Duration.ofSeconds(90),
                restarted.attemptOf(PLAYER).orElseThrow().timeLeft(this.now.get()).orElseThrow());
        this.delays.fireAll();
        Assertions.assertEquals(List.of(AttemptOutcome.TIMED_OUT), recorded());
    }

    @Test
    void anExamChangedWhileTheServerWasDownCancelsTheAttemptAndRefundsTheFee() {
        ExamService restarted = restartedAfterOneAnswer();
        Builder changed = builder();
        changed.firstPrompt = "Q1, reworded";
        // Refunded whatever refund-on-cancel says: the player could not finish what they paid for.
        changed.refundOnCancel = false;
        exam(changed);
        this.players.online.add(PLAYER);

        restarted.join(PLAYER);

        Assertions.assertTrue(restarted.attemptOf(PLAYER).isEmpty());
        Assertions.assertEquals(List.of(AttemptOutcome.EXAM_CHANGED), recorded());
        Assertions.assertEquals(List.of(AttemptOutcome.EXAM_CHANGED), this.events.concluded);
        Assertions.assertEquals(50, this.store.rows.getFirst().percent());
        Assertions.assertTrue(this.saves.rows.isEmpty());
        runIo();
        Assertions.assertEquals(List.of("refund GovEducation 50.0"), this.economy.calls);
        Assertions.assertEquals(List.of(
                "EXAMS » Driving was changed while the server was down, so your attempt was cancelled.",
                "EXAMS » Your $50.00 fee was refunded."), this.players.sent);
    }

    @Test
    void anExamChangedWhileTheServerWasDownCanBeTakenAgainAtOnce() {
        Builder cooling = builder();
        cooling.cooldown = 86400;
        exam(cooling);
        ExamService restarted = restartedAfterOneAnswer();
        cooling.firstPrompt = "Q1, with its typo fixed";
        exam(cooling);
        this.players.online.add(PLAYER);
        restarted.join(PLAYER);
        Assertions.assertEquals(ExamService.StartResult.STARTED, restarted.start(PLAYER, "driver").join());
    }

    @Test
    void anExamRemovedWhileTheServerWasDownIsCancelledAndRefundedUnderItsSavedName() {
        ExamService restarted = restartedAfterOneAnswer();
        this.exams.remove("driver");
        this.players.online.add(PLAYER);

        restarted.join(PLAYER);
        runIo();

        Assertions.assertEquals(List.of(AttemptOutcome.EXAM_CHANGED), recorded());
        Assertions.assertEquals(List.of("refund GovEducation 50.0"), this.economy.calls);
        Assertions.assertEquals("EXAMS » Driving was changed while the server was down, so your attempt was cancelled.",
                this.players.sent.getFirst());
    }

    @Test
    void aSavedAttemptThatCannotBeReadIsCancelledRefundedAndWarnedAbout() {
        start();
        this.service.suspendAll();
        SavedAttempt saved = this.saves.rows.get(PLAYER);
        SavedAttempt misfit = new SavedAttempt(saved.playerId(), saved.examId(), saved.examName(), saved.fingerprint(),
                saved.feeAccount(), saved.fee(), saved.passPercentage(), "not a draw", 2, 1, 1,
                saved.started(), null);
        ExamService restarted = newService();
        restarted.restore(List.of(misfit));

        restarted.join(PLAYER);
        runIo();

        Assertions.assertEquals(List.of(AttemptOutcome.EXAM_CHANGED), recorded());
        Assertions.assertTrue(this.logs.stream().anyMatch(log -> log.getLevel() == Level.WARNING
                && log.getMessage().contains("cannot carry on")), this.logs.toString());
        // Its history still says how far the player had got.
        Assertions.assertEquals(50, this.store.rows.getFirst().percent());
        Assertions.assertTrue(this.economy.calls.contains("refund GovEducation 50.0"), this.economy.calls.toString());
    }

    @Test
    void aFreeExamThatChangedRefundsNothing() {
        Builder free = builder();
        free.cost = 0;
        exam(free);
        ExamService restarted = restartedAfterOneAnswer();
        Builder changed = builder();
        changed.cost = 0;
        changed.firstPrompt = "changed";
        exam(changed);
        this.players.online.add(PLAYER);

        restarted.join(PLAYER);
        runIo();

        Assertions.assertEquals(List.of(), this.economy.calls);
        Assertions.assertEquals(1, this.players.sent.size());
    }

    // ---- answering by letter ----

    @Test
    void aLetterAnswersTheCurrentQuestionInEitherCase() {
        start();
        this.service.answerLetter(PLAYER, "a");
        this.service.answerLetter(PLAYER, "A");
        Assertions.assertEquals(List.of(AttemptOutcome.PASSED), recorded());
    }

    @Test
    void aLetterPastTheAnswersOrNotALetterIsRefused() {
        start();
        this.service.answerLetter(PLAYER, "c");
        this.service.answerLetter(PLAYER, "ab");
        this.service.answerLetter(PLAYER, "1");
        Assertions.assertEquals(0, this.service.attemptOf(PLAYER).orElseThrow().questionIndex());
        Assertions.assertEquals(3, this.players.sent.stream().filter(line -> line.contains("A to B")).count(),
                this.players.sent.toString());
    }
}
