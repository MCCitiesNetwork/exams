package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.core.exam.AnswerLetters;
import com.minecraftcitiesnetwork.exams.core.exam.AnswerResult;
import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.exam.AttemptFactory;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import com.minecraftcitiesnetwork.exams.core.history.RetakeRule;
import com.minecraftcitiesnetwork.exams.paper.config.ExamsSettings;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyCalls;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyProvider;
import com.minecraftcitiesnetwork.exams.paper.economy.ExamFees;
import com.minecraftcitiesnetwork.exams.paper.economy.PaymentResult;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.reward.RewardGranter;
import com.minecraftcitiesnetwork.exams.paper.reward.RewardPlan;
import com.minecraftcitiesnetwork.exams.paper.screen.AnswerHandler;
import com.minecraftcitiesnetwork.exams.paper.screen.Durations;
import com.minecraftcitiesnetwork.exams.paper.screen.ExamText;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.pluginInfrastructure.util.CurrencyFormatter;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The exam flow: start, pay, answer, conclude. Everything here runs on the main thread; economy
 * calls hop off it through {@link EconomyCalls} and back. An attempt is concluded once: taking it
 * out of {@link #active} is the gate every ending goes through, and a timer acts only on the
 * attempt it was scheduled for.
 */
public final class ExamService implements AnswerHandler {

    /** Why a click did or did not start an exam. The player has already been told. */
    public sealed interface StartResult {
        record Started() implements StartResult {
        }

        record ShownAgain() implements StartResult {
        }

        record UnknownExam() implements StartResult {
        }

        record AlreadyTaking() implements StartResult {
        }

        record PaymentPending() implements StartResult {
        }

        record RecordsLoading() implements StartResult {
        }

        record MissingPrerequisites(@NotNull List<String> exams) implements StartResult {
        }

        record Cooldown(@NotNull Duration remaining) implements StartResult {
        }

        record RequirementsNotMet() implements StartResult {
        }

        record InsufficientFunds() implements StartResult {
        }

        record PaymentFailed() implements StartResult {
        }

        /** Paid, but gone before the exam could start; refunded. */
        record PlayerLeft() implements StartResult {
        }

        /** A listener cancelled {@code ExamCommenceEvent}; refunded. */
        record CancelledByPlugin() implements StartResult {
        }

        record Error() implements StartResult {
        }
    }

    /** An open attempt, with what was paid for it and its timers. */
    private static final class Active {
        final Attempt attempt;
        final double fee;
        @Nullable Delays.Scheduled deadline;
        @Nullable Delays.Scheduled grace;
        /** The grace timer that may still act; a rejoin clears it, so an older timer does nothing. */
        @Nullable Object graceToken;

        Active(@NotNull Attempt attempt, double fee) {
            this.attempt = attempt;
            this.fee = fee;
        }
    }

    private final Map<UUID, Active> active = new HashMap<>();
    private final Set<UUID> paying = new HashSet<>();
    private final Supplier<Map<String, ExamDefinition>> exams;
    private final Supplier<ExamsSettings> settings;
    private final MessageContainer messages;
    private final ExamPlayers players;
    private final ExamEvents events;
    private final Delays delays;
    private final EconomyProvider economy;
    private final EconomyCalls economyCalls;
    private final RewardGranter rewards;
    private final HistoryService history;
    private final AttemptFactory attempts;
    private final Executor mainThread;
    private final Supplier<Instant> clock;
    private final Logger logger;

    public ExamService(@NotNull Supplier<Map<String, ExamDefinition>> exams, @NotNull Supplier<ExamsSettings> settings,
                       @NotNull MessageContainer messages, @NotNull ExamPlayers players, @NotNull ExamEvents events,
                       @NotNull Delays delays, @NotNull EconomyProvider economy, @NotNull EconomyCalls economyCalls,
                       @NotNull RewardGranter rewards, @NotNull HistoryService history, @NotNull AttemptFactory attempts,
                       @NotNull Executor mainThread, @NotNull Supplier<Instant> clock, @NotNull Logger logger) {
        this.exams = exams;
        this.settings = settings;
        this.messages = messages;
        this.players = players;
        this.events = events;
        this.delays = delays;
        this.economy = economy;
        this.economyCalls = economyCalls;
        this.rewards = rewards;
        this.history = history;
        this.attempts = attempts;
        this.mainThread = mainThread;
        this.clock = clock;
        this.logger = logger;
    }

    public @NotNull Optional<Attempt> attemptOf(@NotNull UUID player) {
        return Optional.ofNullable(this.active.get(player)).map(open -> open.attempt);
    }

    // ---- starting ----

    /** A click on an exam block. */
    public @NotNull CompletableFuture<StartResult> start(@NotNull UUID player, @NotNull String examId) {
        ExamDefinition exam = this.exams.get().get(examId);
        if (exam == null) {
            send(player, MessageKeys.TRIGGER_UNKNOWN_EXAM, MessageContainer.value("exam", examId));
            return done(new StartResult.UnknownExam());
        }
        Active open = this.active.get(player);
        if (open != null) {
            if (open.attempt.examId().equals(examId)) {
                showCurrent(player, open);
                return done(new StartResult.ShownAgain());
            }
            send(player, MessageKeys.START_ALREADY_TAKING, examName(open.attempt.exam()));
            return done(new StartResult.AlreadyTaking());
        }
        if (this.paying.contains(player)) {
            send(player, MessageKeys.START_PAYMENT_PENDING);
            return done(new StartResult.PaymentPending());
        }
        Optional<PlayerRecord> record = this.history.recordOf(player);
        if (record.isEmpty()) {
            send(player, MessageKeys.START_RECORDS_LOADING);
            return done(new StartResult.RecordsLoading());
        }
        List<String> missing = exam.prerequisites().stream()
                .filter(need -> !record.get().exam(need).passed()
                        && !this.players.hasPermission(player, RewardPlan.examNode(need)))
                .toList();
        if (!missing.isEmpty()) {
            send(player, MessageKeys.START_MISSING_PREREQUISITES, MessageContainer.markup("exams", Component.join(
                    JoinConfiguration.separator(this.messages.messageFor(MessageKeys.START_PREREQUISITE_SEPARATOR)),
                    missing.stream().map(this::nameOf).toList())));
            return done(new StartResult.MissingPrerequisites(missing));
        }
        Duration wait = RetakeRule.remaining(record.get().exam(examId), exam.retakeCooldownSeconds(), this.clock.get());
        if (wait.isPositive()) {
            send(player, MessageKeys.START_COOLDOWN, examName(exam),
                    MessageContainer.markup("time", Durations.format(this.messages, wait)));
            return done(new StartResult.Cooldown(wait));
        }
        List<Component> failures = this.players.requirementFailures(player, exam.requirements());
        if (!failures.isEmpty()) {
            failures.forEach(failure -> this.players.send(player, failure));
            return done(new StartResult.RequirementsNotMet());
        }
        if (!ExamFees.due(exam.cost())) {
            return commence(player, exam, 0);
        }
        double fee = ExamFees.payable(exam.cost());
        this.paying.add(player);
        return this.economyCalls.run(this.economy,
                        () -> this.economy.charge(player, exam.feeAccount(), fee, "Exam fee: " + exam.id()))
                .handle((result, failure) -> {
                    this.paying.remove(player);
                    if (failure != null) {
                        this.logger.log(Level.SEVERE, "Could not charge " + player + " the " + fee + " fee for " + exam.id(),
                                failure);
                        send(player, MessageKeys.COMMON_ERROR);
                        return done(new StartResult.Error());
                    }
                    return afterCharge(player, exam, fee, result);
                })
                .thenCompose(Function.identity());
    }

    private @NotNull CompletableFuture<StartResult> afterCharge(@NotNull UUID player, @NotNull ExamDefinition exam, double fee,
                                                                @NotNull PaymentResult result) {
        return switch (result) {
            case PaymentResult.InsufficientFunds ignored -> {
                send(player, MessageKeys.START_NOT_ENOUGH_MONEY, amount(fee));
                yield done(new StartResult.InsufficientFunds());
            }
            case PaymentResult.Failed failed -> {
                this.logger.warning("Could not charge " + player + " the " + fee + " fee for " + exam.id() + " through "
                        + this.economy.name() + ": " + failed.reason());
                send(player, MessageKeys.START_PAYMENT_FAILED);
                yield done(new StartResult.PaymentFailed());
            }
            case PaymentResult.Success ignored -> {
                if (!this.players.online(player)) {
                    yield refund(player, exam, fee).thenApply(refunded -> new StartResult.PlayerLeft());
                }
                send(player, MessageKeys.START_PAID, examName(exam), amount(fee));
                yield commence(player, exam, fee);
            }
        };
    }

    /** Builds the attempt and, unless a listener cancels it, opens it. {@code exam} is the one clicked, even after a reload. */
    private @NotNull CompletableFuture<StartResult> commence(@NotNull UUID player, @NotNull ExamDefinition exam, double fee) {
        Instant now = this.clock.get();
        Attempt attempt = this.attempts.create(exam, player, now);
        if (!this.events.commence(attempt)) {
            send(player, MessageKeys.START_CANCELLED_BY_PLUGIN);
            if (fee <= 0) {
                return done(new StartResult.CancelledByPlugin());
            }
            return refund(player, exam, fee).thenApply(refunded -> new StartResult.CancelledByPlugin());
        }
        Active open = new Active(attempt, fee);
        this.active.put(player, open);
        attempt.deadline().ifPresent(deadline -> {
            open.deadline = this.delays.schedule(Duration.between(now, deadline),
                    () -> conclude(open, AttemptOutcome.TIMED_OUT));
            send(player, MessageKeys.START_TIME_LIMIT, examName(exam),
                    MessageContainer.markup("time", Durations.format(this.messages, Duration.between(now, deadline))));
        });
        this.players.runCommands(player, exam.takeCommands());
        this.players.show(player, attempt, now, this);
        return done(new StartResult.Started());
    }

    // ---- answering ----

    @Override
    public void answer(@NotNull Player player, int questionIndex, int answerIndex) {
        answer(player.getUniqueId(), questionIndex, answerIndex);
    }

    /** An answer from a dialog, a form or a command, by the position shown. */
    public void answer(@NotNull UUID player, int questionIndex, int answerIndex) {
        Active open = this.active.get(player);
        if (open == null) {
            send(player, MessageKeys.ANSWER_NOT_TAKING_EXAM);
            return;
        }
        if (open.attempt.expired(this.clock.get())) {
            conclude(open, AttemptOutcome.TIMED_OUT);
            return;
        }
        Optional<ShownQuestion> question = open.attempt.currentQuestion();
        switch (open.attempt.answer(questionIndex, answerIndex)) {
            case AnswerResult.Accepted ignored -> showCurrent(player, open);
            case AnswerResult.Finished ignored -> {
                this.players.closeScreen(player);
                conclude(open, open.attempt.passed() ? AttemptOutcome.PASSED : AttemptOutcome.FAILED);
            }
            case AnswerResult.StaleQuestion ignored -> {
                // From a screen that outlived its question; the client chose to send it.
            }
            case AnswerResult.NoSuchAnswer ignored -> question.ifPresent(shown ->
                    send(player, MessageKeys.ANSWER_NO_SUCH_ANSWER,
                            MessageContainer.value("first", String.valueOf(AnswerLetters.letter(0))),
                            MessageContainer.value("last", String.valueOf(AnswerLetters.letter(shown.answers().size() - 1)))));
        }
    }

    /** {@code /exams <letter>}: answers the current question. A letter is one character, either case. */
    public void answerLetter(@NotNull UUID player, @NotNull String letter) {
        Active open = this.active.get(player);
        if (open == null) {
            send(player, MessageKeys.ANSWER_NOT_TAKING_EXAM);
            return;
        }
        // An index no question has, so a bad letter gets the same reply as one past the answers.
        int index = letter.length() == 1
                ? AnswerLetters.index(letter.charAt(0)).orElse(-1)
                : -1;
        answer(player, open.attempt.questionIndex(), index);
    }

    /** {@code /exams show}. */
    public void show(@NotNull UUID player) {
        Active open = this.active.get(player);
        if (open == null) {
            send(player, MessageKeys.ANSWER_NOT_TAKING_EXAM);
            return;
        }
        showCurrent(player, open);
    }

    private void showCurrent(@NotNull UUID player, @NotNull Active open) {
        Instant now = this.clock.get();
        if (open.attempt.expired(now)) {
            conclude(open, AttemptOutcome.TIMED_OUT);
            return;
        }
        this.players.show(player, open.attempt, now, this);
    }

    // ---- ending ----

    /** {@code /exams cancel}. */
    public void cancel(@NotNull UUID player) {
        Active open = this.active.get(player);
        if (open == null) {
            send(player, MessageKeys.ANSWER_NOT_TAKING_EXAM);
            return;
        }
        this.players.closeScreen(player);
        conclude(open, AttemptOutcome.CANCELLED);
        send(player, MessageKeys.CANCEL_CANCELLED);
        if (open.fee <= 0) {
            return;
        }
        ExamDefinition exam = open.attempt.exam();
        if (!exam.refundOnCancel()) {
            send(player, MessageKeys.CANCEL_NOT_REFUNDED);
            return;
        }
        refund(player, exam, open.fee).thenAccept(result -> {
            if (result instanceof PaymentResult.Success) {
                send(player, MessageKeys.CANCEL_REFUNDED, amount(open.fee));
            } else {
                send(player, MessageKeys.CANCEL_REFUND_FAILED);
            }
        });
    }

    /** The player left. Call after they are gone. */
    public void quit(@NotNull UUID player) {
        Active open = this.active.get(player);
        if (open == null) {
            return;
        }
        long grace = this.settings.get().disconnectGraceSeconds();
        if (grace <= 0) {
            conclude(open, AttemptOutcome.ABANDONED);
            return;
        }
        Object token = new Object();
        open.graceToken = token;
        open.grace = this.delays.schedule(Duration.ofSeconds(grace), () -> {
            if (open.graceToken == token && !this.players.online(player)) {
                conclude(open, AttemptOutcome.ABANDONED);
            }
        });
    }

    /** The player joined: an attempt kept through the grace time carries on. */
    public void join(@NotNull UUID player) {
        Active open = this.active.get(player);
        if (open == null) {
            return;
        }
        open.graceToken = null;
        if (open.grace != null) {
            open.grace.cancel();
            open.grace = null;
        }
        showCurrent(player, open);
    }

    /** The server is stopping: every open attempt ends as abandoned, now, without scheduling anything. */
    public void abandonAll() {
        for (Active open : new ArrayList<>(this.active.values())) {
            conclude(open, AttemptOutcome.ABANDONED);
        }
    }

    private void conclude(@NotNull Active open, @NotNull AttemptOutcome outcome) {
        Attempt attempt = open.attempt;
        UUID player = attempt.playerId();
        if (!this.active.remove(player, open)) {
            return;
        }
        if (open.deadline != null) {
            open.deadline.cancel();
        }
        if (open.grace != null) {
            open.grace.cancel();
        }
        double percent = attempt.score() * 100;
        this.history.record(new AttemptRecord(player, attempt.examId(), outcome, percent, attempt.started(), this.clock.get()));
        this.events.conclude(attempt, outcome);
        ExamDefinition exam = attempt.exam();
        String resultKey = switch (outcome) {
            case PASSED -> MessageKeys.RESULT_PASSED;
            case FAILED -> MessageKeys.RESULT_FAILED;
            case TIMED_OUT -> MessageKeys.RESULT_TIMED_OUT;
            case CANCELLED, ABANDONED -> null;
        };
        if (resultKey != null) {
            send(player, MessageKeys.RESULT_SCORE, MessageContainer.value("score", String.valueOf(Math.round(percent))));
            send(player, resultKey, examName(exam));
        }
        if (outcome == AttemptOutcome.PASSED) {
            grantThenRunPassCommands(player, exam);
        }
    }

    /** Pass commands such as a Discord role sync must see the new groups, so they wait for the rewards. */
    private void grantThenRunPassCommands(@NotNull UUID player, @NotNull ExamDefinition exam) {
        CompletableFuture<Void> granting;
        try {
            granting = this.rewards.grant(player, RewardPlan.of(exam.id(), exam.rewards()));
        } catch (RuntimeException ex) {
            granting = CompletableFuture.failedFuture(ex);
        }
        granting.handleAsync((ignored, failure) -> {
            if (failure != null) {
                this.logger.log(Level.SEVERE, "Could not grant the rewards of " + exam.id() + " to " + player
                        + "; its pass commands run anyway", failure);
            }
            this.players.runCommands(player, exam.passCommands());
            return null;
        }, this.mainThread);
    }

    // ---- helpers ----

    /** Gives a fee back. A failure is logged SEVERE: otherwise that money is lost without a trace. */
    private @NotNull CompletableFuture<PaymentResult> refund(@NotNull UUID player, @NotNull ExamDefinition exam, double fee) {
        String what = fee + " from " + (exam.feeAccount() == null ? "Exams' account" : exam.feeAccount()) + " to " + player
                + " for " + exam.id();
        return this.economyCalls.run(this.economy,
                        () -> this.economy.refund(player, exam.feeAccount(), fee, "Exam refund: " + exam.id()))
                .handle((result, failure) -> {
                    if (failure != null) {
                        this.logger.log(Level.SEVERE, "Could not refund " + what, failure);
                        return new PaymentResult.Failed(String.valueOf(failure.getMessage()));
                    }
                    if (result instanceof PaymentResult.Failed failed) {
                        this.logger.severe("Could not refund " + what + ": " + failed.reason());
                    } else if (result instanceof PaymentResult.InsufficientFunds) {
                        this.logger.severe("Could not refund " + what + ": the account does not have it");
                    }
                    return result;
                });
    }

    private @NotNull Component nameOf(@NotNull String examId) {
        ExamDefinition exam = this.exams.get().get(examId);
        return exam == null ? Component.text(examId) : ExamText.of(exam.name());
    }

    private static @NotNull TagResolver examName(@NotNull ExamDefinition exam) {
        return MessageContainer.markup("exam", ExamText.of(exam.name()));
    }

    private static @NotNull TagResolver amount(double fee) {
        return MessageContainer.value("amount", CurrencyFormatter.format(fee));
    }

    private void send(@NotNull UUID player, @NotNull String key,
                      @NotNull TagResolver... resolvers) {
        this.players.send(player, this.messages.messageFor(key, resolvers));
    }

    private static @NotNull CompletableFuture<StartResult> done(@NotNull StartResult result) {
        return CompletableFuture.completedFuture(result);
    }
}
