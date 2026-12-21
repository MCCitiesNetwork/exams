package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.exam.AttemptFactory;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.Question;
import com.minecraftcitiesnetwork.exams.core.exam.Rewards;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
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
        public void conclude(@NotNull Attempt attempt, @NotNull AttemptOutcome outcome) {
            this.concluded.add(outcome);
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
        public boolean blocking() {
            return this.blocking;
        }

        @Override
        public @NotNull PaymentResult charge(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo) {
            this.calls.add("charge " + account + " " + amount);
            return this.chargeResults.isEmpty() ? new PaymentResult.Success() : this.chargeResults.removeFirst();
        }

        @Override
        public @NotNull PaymentResult refund(@NotNull UUID player, @Nullable String account, double amount, @NotNull String memo) {
            this.calls.add("refund " + account + " " + amount);
            return this.refundResults.isEmpty() ? new PaymentResult.Success() : this.refundResults.removeFirst();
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
    private final List<Runnable> pendingIo = new ArrayList<>();
    private final AtomicReference<Instant> now = new AtomicReference<>(T0);
    private final Map<String, ExamDefinition> exams = new HashMap<>();
    private final AtomicReference<ExamsSettings> settings = new AtomicReference<>(new ExamsSettings(5, 0, 60, "Exams"));
    private final List<LogRecord> logs = new ArrayList<>();
    private final HistoryService history = new HistoryService(this.store, Runnable::run, Runnable::run, message -> { });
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
        this.service = new ExamService(() -> this.exams, this.settings::get, TestMessages.shipped(), this.players,
                this.events, this.delays, this.economy, new EconomyCalls(this.pendingIo::add, Runnable::run), this.rewards,
                this.history, new AttemptFactory(new Random(1)), Runnable::run, this.now::get, logger);
        this.history.load(PLAYER);
        exam(builder());
    }

    private void runIo() {
        while (!this.pendingIo.isEmpty()) {
            this.pendingIo.removeFirst().run();
        }
    }

    // ---- exam fixtures: two questions, the right answer is always A ----

    private static final class Builder {
        String id = "driver";
        double cost = 50;
        List<String> need = List.of();
        boolean refundOnCancel;
        long cooldown;
        long timeLimit;
        List<String> take = List.of("take %player_name%");
        List<String> pass = List.of("pass %player_name%");

        ExamDefinition build() {
            List<Question> questions = List.of(
                    new Question("Q1", List.of("right", "wrong"), 0, false),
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
    void aCancelledCommenceEventRefunds() {
        this.events.cancelCommence = true;
        Assertions.assertEquals(ExamService.StartResult.CANCELLED_BY_PLUGIN, start());
        Assertions.assertEquals(List.of("charge GovEducation 50.0", "refund GovEducation 50.0"), this.economy.calls);
        Assertions.assertEquals(List.of(), this.players.commands);
    }

    @Test
    void aFailedRefundIsLoggedAsSevere() {
        this.events.cancelCommence = true;
        this.economy.refundResults.add(new PaymentResult.Failed("down"));
        start();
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
        this.delays.fireAll();
        Assertions.assertEquals(List.of(AttemptOutcome.TIMED_OUT), recorded());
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
        this.service.abandonAll();
        Assertions.assertEquals(List.of(AttemptOutcome.PASSED), recorded());
        Assertions.assertEquals(0, this.delays.live());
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

    @Test
    void stoppingAbandonsEveryOpenAttemptAtOnce() {
        start();
        this.service.abandonAll();
        Assertions.assertEquals(List.of(AttemptOutcome.ABANDONED), recorded());
        Assertions.assertTrue(this.service.attemptOf(PLAYER).isEmpty());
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
