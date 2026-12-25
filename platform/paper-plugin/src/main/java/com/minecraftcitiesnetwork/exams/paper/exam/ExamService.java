package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.api.AttemptOutcome;
import com.minecraftcitiesnetwork.exams.api.ExamAttempt;
import com.minecraftcitiesnetwork.exams.core.exam.AnswerLetters;
import com.minecraftcitiesnetwork.exams.core.exam.AnswerResult;
import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.exam.AttemptFactory;
import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.exam.SavedAttempt;
import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.core.history.AttemptRecord;
import com.minecraftcitiesnetwork.exams.core.history.ExamPasses;
import com.minecraftcitiesnetwork.exams.core.history.PlayerRecord;
import com.minecraftcitiesnetwork.exams.core.history.RetakeRule;
import com.minecraftcitiesnetwork.exams.paper.UnfinishedWork;
import com.minecraftcitiesnetwork.exams.paper.config.ExamsSettings;
import com.minecraftcitiesnetwork.exams.paper.economy.Amounts;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyCalls;
import com.minecraftcitiesnetwork.exams.paper.economy.EconomyProvider;
import com.minecraftcitiesnetwork.exams.paper.economy.PaymentResult;
import com.minecraftcitiesnetwork.exams.paper.history.HistoryService;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.reward.RewardGranter;
import com.minecraftcitiesnetwork.exams.paper.reward.RewardPlan;
import com.minecraftcitiesnetwork.exams.paper.screen.AnswerHandler;
import com.minecraftcitiesnetwork.exams.paper.screen.Durations;
import com.minecraftcitiesnetwork.exams.paper.screen.ExamText;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The exam flow: start, pay, answer, conclude. Everything here runs on the main thread; economy
 * calls hop off it through {@link EconomyCalls} and back. An open attempt is concluded once: taking
 * it out of {@link #active} is the gate its ending goes through, and a timer acts only on the
 * attempt it was scheduled for. A saved attempt that cannot carry on was never open; it ends in
 * {@link #cancelChanged}. Both leave their traces through {@link #recordEnd}.
 */
public final class ExamService implements AnswerHandler {

    /** Why a click did or did not start an exam. The player has already been told, so callers may ignore it. */
    public enum StartResult {
        STARTED,
        SHOWN_AGAIN,
        UNKNOWN_EXAM,
        ALREADY_TAKING,
        PAYMENT_PENDING,
        RECORDS_LOADING,
        MISSING_PREREQUISITES,
        COOLDOWN,
        REQUIREMENTS_NOT_MET,
        INSUFFICIENT_FUNDS,
        PAYMENT_FAILED,
        /** Paid, but gone before the exam could start; refunded. */
        PLAYER_LEFT,
        /** Paid, but the server is stopping; refunded. */
        SERVER_STOPPING,
        /** A listener cancelled {@code ExamCommenceEvent}; refunded. */
        CANCELLED_BY_PLUGIN,
        ERROR
    }

    /** An open attempt, with what was paid for it and its timers. */
    private static final class Active {
        final Attempt attempt;
        final double fee;
        /** Where the fee went, as the economy named it: a refund comes from there. */
        final @Nullable String feeAccount;
        @Nullable Delays.Scheduled deadline;
        @Nullable Delays.Scheduled grace;
        /** When the player, who is away, has been away too long. Set as long as {@link #grace} is. */
        @Nullable Instant graceEnds;

        Active(@NotNull Attempt attempt, double fee, @Nullable String feeAccount) {
            this.attempt = attempt;
            this.fee = fee;
            this.feeAccount = feeAccount;
        }

        @NotNull SavedAttempt saved(@NotNull Instant now) {
            return SavedAttempt.of(this.attempt, this.fee, this.feeAccount, now);
        }

        void stopTimers() {
            if (this.deadline != null) {
                this.deadline.cancel();
            }
            stopGrace();
        }

        void stopGrace() {
            if (this.grace != null) {
                this.grace.cancel();
                this.grace = null;
                this.graceEnds = null;
            }
        }

        /**
         * How the attempt ended if the grace time is over and its timer has not run: timers run on
         * ticks, and an empty server pauses. Null while the attempt goes on.
         */
        @Nullable AttemptOutcome endedWhileAway(@NotNull Instant now) {
            if (this.graceEnds == null || now.isBefore(this.graceEnds)) {
                return null;
            }
            return this.attempt.expired(this.graceEnds) ? AttemptOutcome.TIMED_OUT : AttemptOutcome.ABANDONED;
        }
    }

    private final Map<UUID, Active> active = new HashMap<>();
    /** Attempts saved before the last restart whose player has not joined since. */
    private final Map<UUID, SavedAttempt> waiting = new HashMap<>();
    private final Set<UUID> paying = new HashSet<>();
    private final Supplier<Map<String, ExamDefinition>> exams;
    private final Supplier<ExamsSettings> settings;
    private final MessageContainer messages;
    private final ExamPlayers players;
    private final ExamEvents events;
    private final Delays delays;
    private final Supplier<EconomyProvider> economy;
    private final EconomyCalls economyCalls;
    private final RewardGranter rewards;
    private final HistoryService history;
    private final AttemptFactory attempts;
    private final SavedAttempts saved;
    private final UnfinishedWork unfinished;
    private final Supplier<Instant> clock;
    private final Logger logger;
    private boolean stopping;

    public ExamService(@NotNull Supplier<Map<String, ExamDefinition>> exams, @NotNull Supplier<ExamsSettings> settings,
                       @NotNull MessageContainer messages, @NotNull ExamPlayers players, @NotNull ExamEvents events,
                       @NotNull Delays delays, @NotNull Supplier<EconomyProvider> economy, @NotNull EconomyCalls economyCalls,
                       @NotNull RewardGranter rewards, @NotNull HistoryService history, @NotNull AttemptFactory attempts,
                       @NotNull SavedAttempts saved, @NotNull UnfinishedWork unfinished, @NotNull Supplier<Instant> clock,
                       @NotNull Logger logger) {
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
        this.saved = saved;
        this.unfinished = unfinished;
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
            send(player, MessageKeys.BLOCK_UNKNOWN_EXAM, MessageContainer.value("exam", examId));
            return done(StartResult.UNKNOWN_EXAM);
        }
        Active open = this.active.get(player);
        if (open != null) {
            if (open.attempt.examId().equals(examId)) {
                showCurrent(player, open);
                return done(StartResult.SHOWN_AGAIN);
            }
            send(player, MessageKeys.START_ALREADY_TAKING, ExamText.name(open.attempt.exam()));
            return done(StartResult.ALREADY_TAKING);
        }
        if (this.paying.contains(player)) {
            send(player, MessageKeys.START_PAYMENT_PENDING);
            return done(StartResult.PAYMENT_PENDING);
        }
        Optional<PlayerRecord> record = this.history.recordOf(player);
        if (record.isEmpty()) {
            // A load that failed at join is tried again here, so the next click can work.
            this.history.loadIfMissing(player);
            send(player, MessageKeys.START_RECORDS_LOADING);
            return done(StartResult.RECORDS_LOADING);
        }
        List<String> missing = exam.prerequisites().stream()
                .filter(need -> !ExamPasses.passed(record.get().exam(need), need,
                        node -> this.players.hasPermission(player, node)))
                .toList();
        if (!missing.isEmpty()) {
            send(player, MessageKeys.START_MISSING_PREREQUISITES, MessageContainer.markup("exams", Component.join(
                    JoinConfiguration.separator(this.messages.messageFor(MessageKeys.START_PREREQUISITE_SEPARATOR)),
                    missing.stream().map(need -> ExamText.nameOf(need, this.exams.get())).toList())));
            return done(StartResult.MISSING_PREREQUISITES);
        }
        Duration wait = RetakeRule.remaining(record.get().exam(examId), exam.retakeCooldownSeconds(), this.clock.get());
        if (wait.isPositive()) {
            send(player, MessageKeys.START_COOLDOWN, ExamText.name(exam),
                    MessageContainer.markup("time", Durations.format(this.messages, wait)));
            return done(StartResult.COOLDOWN);
        }
        List<Component> failures = this.players.requirementFailures(player, exam.requirements());
        if (!failures.isEmpty()) {
            failures.forEach(failure -> this.players.send(player, failure));
            return done(StartResult.REQUIREMENTS_NOT_MET);
        }
        double fee = exam.cost();
        if (fee <= 0) {
            return commence(player, exam, 0, null);
        }
        this.paying.add(player);
        EconomyProvider economy = this.economy.get();
        return this.economyCalls.run(economy, "charging " + player + " the " + fee + " fee for " + exam.id(),
                        () -> economy.charge(player, exam.feeAccount(), fee, "Exam fee: " + exam.id()))
                .handle((result, failure) -> {
                    this.paying.remove(player);
                    if (failure != null) {
                        this.logger.log(Level.SEVERE, "Could not charge " + player + " the " + fee + " fee for " + exam.id(),
                                failure);
                        send(player, MessageKeys.COMMON_ERROR);
                        return done(StartResult.ERROR);
                    }
                    return afterCharge(player, exam, fee, result);
                })
                .thenCompose(Function.identity());
    }

    private @NotNull CompletableFuture<StartResult> afterCharge(@NotNull UUID player, @NotNull ExamDefinition exam, double fee,
                                                                @NotNull PaymentResult result) {
        return switch (result) {
            case PaymentResult.InsufficientFunds ignored -> {
                send(player, MessageKeys.START_NOT_ENOUGH_MONEY, Amounts.amount(fee));
                yield done(StartResult.INSUFFICIENT_FUNDS);
            }
            case PaymentResult.Failed failed -> {
                this.logger.warning("Could not charge " + player + " the " + fee + " fee for " + exam.id() + " through "
                        + this.economy.get().name() + ": " + failed.reason());
                send(player, MessageKeys.START_PAYMENT_FAILED);
                yield done(StartResult.PAYMENT_FAILED);
            }
            case PaymentResult.Success paid -> {
                if (this.stopping) {
                    yield refundAndTell(player, paid.account(), exam.id(), fee).thenApply(refunded -> StartResult.SERVER_STOPPING);
                }
                if (!this.players.online(player)) {
                    yield refund(player, paid.account(), exam.id(), fee).thenApply(refunded -> StartResult.PLAYER_LEFT);
                }
                send(player, MessageKeys.START_PAID, ExamText.name(exam), Amounts.amount(fee));
                yield commence(player, exam, fee, paid.account());
            }
        };
    }

    /** Builds the attempt and, unless a listener cancels it, opens it. {@code exam} is the one clicked, even after a reload. */
    private @NotNull CompletableFuture<StartResult> commence(@NotNull UUID player, @NotNull ExamDefinition exam, double fee,
                                                             @Nullable String feeAccount) {
        Instant now = this.clock.get();
        Attempt attempt = this.attempts.create(exam, player, now);
        // A listener that kicks the player needs no check here: Paper lets the kick through after this
        // returns, so their quit finds the attempt open and ends it.
        if (!this.events.commence(attempt)) {
            send(player, MessageKeys.START_CANCELLED_BY_PLUGIN);
            if (fee <= 0) {
                return done(StartResult.CANCELLED_BY_PLUGIN);
            }
            return refundAndTell(player, feeAccount, exam.id(), fee).thenApply(refunded -> StartResult.CANCELLED_BY_PLUGIN);
        }
        Active open = open(attempt, fee, feeAccount, now);
        this.saved.save(open.saved(now));
        attempt.timeLeft(now).ifPresent(left -> send(player, MessageKeys.START_TIME_LIMIT, ExamText.name(exam),
                MessageContainer.markup("time", Durations.format(this.messages, left))));
        this.players.runCommands(player, exam.takeCommands());
        this.players.show(player, attempt, now, this);
        return done(StartResult.STARTED);
    }

    /** Makes the attempt the player's open one, with a timer for its time limit. */
    private @NotNull Active open(@NotNull Attempt attempt, double fee, @Nullable String feeAccount, @NotNull Instant now) {
        Active open = new Active(attempt, fee, feeAccount);
        this.active.put(attempt.playerId(), open);
        attempt.timeLeft(now).ifPresent(left ->
                open.deadline = this.delays.schedule(left, () -> conclude(open, AttemptOutcome.TIMED_OUT)));
        return open;
    }

    // ---- answering ----

    /** An answer from a dialog, a form or a command, by the position shown. */
    @Override
    public void answer(@NotNull UUID player, int questionIndex, int answerIndex) {
        Active open = openOrTell(player);
        if (open == null) {
            return;
        }
        if (open.attempt.expired(this.clock.get())) {
            conclude(open, AttemptOutcome.TIMED_OUT);
            return;
        }
        Optional<ShownQuestion> question = open.attempt.currentQuestion();
        switch (open.attempt.answer(questionIndex, answerIndex)) {
            case AnswerResult.Accepted ignored -> {
                this.saved.save(open.saved(this.clock.get()));
                showCurrent(player, open);
            }
            case AnswerResult.Finished ignored ->
                    conclude(open, open.attempt.passed() ? AttemptOutcome.PASSED : AttemptOutcome.FAILED);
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
        Active open = openOrTell(player);
        if (open == null) {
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
        Active open = openOrTell(player);
        if (open != null) {
            showCurrent(player, open);
        }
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
        Active open = openOrTell(player);
        if (open == null) {
            return;
        }
        // The timer counts ticks, so on a slow server it comes late: that must not buy a refund.
        if (open.attempt.expired(this.clock.get())) {
            conclude(open, AttemptOutcome.TIMED_OUT);
            return;
        }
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
        refundAndTell(player, open.feeAccount, exam.id(), open.fee);
    }

    /** Gives the fee back and tells the player how that went. */
    private @NotNull CompletableFuture<PaymentResult> refundAndTell(@NotNull UUID player, @Nullable String account,
                                                                    @NotNull String examId, double fee) {
        return refund(player, account, examId, fee).thenApply(result -> {
            if (result instanceof PaymentResult.Success) {
                send(player, MessageKeys.CANCEL_REFUNDED, Amounts.amount(fee));
            } else {
                send(player, MessageKeys.CANCEL_REFUND_FAILED);
            }
            return result;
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
        // Both run on the main thread, so a cancelled timer never runs: only the latest one can act.
        open.stopGrace();
        open.graceEnds = this.clock.get().plusSeconds(grace);
        open.grace = this.delays.schedule(Duration.ofSeconds(grace), () -> {
            if (!this.players.online(player)) {
                conclude(open, AttemptOutcome.ABANDONED);
            }
        });
    }

    /** The player joined: an attempt kept through the grace time, or saved before a restart, carries on. */
    public void join(@NotNull UUID player) {
        SavedAttempt saved = this.waiting.remove(player);
        if (saved != null) {
            resume(player, saved);
            return;
        }
        Active open = this.active.get(player);
        if (open == null) {
            return;
        }
        AttemptOutcome ended = open.endedWhileAway(this.clock.get());
        if (ended != null) {
            conclude(open, ended);
            return;
        }
        open.stopGrace();
        showCurrent(player, open);
    }

    // ---- restarts ----

    /**
     * The server is stopping: every open attempt is saved with the time it has left, and its
     * timers stop. None ends, so no event fires: each carries on when its player is next back. A
     * payment that goes through from here on is refunded, as its exam cannot start.
     *
     * <p>An attempt whose player was already away past the grace time does end here: only its timer is late.
     */
    public void suspendAll() {
        this.stopping = true;
        Instant now = this.clock.get();
        for (Active open : List.copyOf(this.active.values())) {
            AttemptOutcome ended = open.endedWhileAway(now);
            if (ended != null) {
                conclude(open, ended);
                continue;
            }
            open.stopTimers();
            this.saved.save(open.saved(now));
        }
        this.active.clear();
    }

    /** At startup: attempts saved before the restart, each to carry on when its player joins. */
    public void restore(@NotNull List<SavedAttempt> saved) {
        saved.forEach(attempt -> this.waiting.put(attempt.playerId(), attempt));
    }

    /**
     * A saved attempt whose player is back. Its clock starts again with the time it had left. If
     * its exam is gone or its questions changed, it cannot carry on: it ends there, and the fee goes
     * back whatever the exam says about refunds, as the player could not finish.
     */
    private void resume(@NotNull UUID player, @NotNull SavedAttempt saved) {
        Instant now = this.clock.get();
        ExamDefinition exam = this.exams.get().get(saved.examId());
        Attempt attempt = null;
        if (exam != null && saved.fits(exam)) {
            try {
                attempt = this.attempts.restore(exam, saved, now);
            } catch (IllegalArgumentException ex) {
                this.logger.warning("The saved attempt at " + saved.examId() + " by " + player
                        + " cannot carry on, so it is cancelled: " + ex.getMessage());
            }
        }
        if (attempt == null) {
            cancelChanged(player, saved);
            return;
        }
        Active open = open(attempt, saved.fee(), saved.feeAccount(), now);
        send(player, MessageKeys.RESUME_RESUMED, ExamText.name(exam),
                MessageContainer.value("number", String.valueOf(attempt.questionIndex() + 1)),
                MessageContainer.value("count", String.valueOf(attempt.questionCount())));
        showCurrent(player, open);
    }

    /** A saved attempt whose exam changed or went: never opened, so it ends here rather than in {@link #conclude}. */
    private void cancelChanged(@NotNull UUID player, @NotNull SavedAttempt saved) {
        recordEnd(saved, saved.started(), AttemptOutcome.EXAM_CHANGED);
        send(player, MessageKeys.RESUME_EXAM_CHANGED, MessageContainer.markup("exam", ExamText.of(saved.examName())));
        if (saved.fee() > 0) {
            refundAndTell(player, saved.feeAccount(), saved.examId(), saved.fee());
        }
    }

    private void conclude(@NotNull Active open, @NotNull AttemptOutcome outcome) {
        Attempt attempt = open.attempt;
        UUID player = attempt.playerId();
        if (!this.active.remove(player, open)) {
            return;
        }
        open.stopTimers();
        // First, so nothing that follows is hidden behind a question that no longer takes an answer.
        this.players.closeScreen(player);
        recordEnd(attempt, attempt.started(), outcome);
        ExamDefinition exam = attempt.exam();
        if (outcome.scored()) {
            send(player, MessageKeys.RESULT_SCORE, MessageContainer.value("score", String.valueOf(Math.round(attempt.score() * 100))));
            // Exhaustive, so a new outcome does not compile until it has its wording.
            send(player, switch (outcome) {
                case PASSED -> MessageKeys.RESULT_PASSED;
                case FAILED -> MessageKeys.RESULT_FAILED;
                case TIMED_OUT -> MessageKeys.RESULT_TIMED_OUT;
                case CANCELLED, ABANDONED, EXAM_CHANGED -> throw new IllegalStateException(outcome + " is not scored");
            }, ExamText.name(exam));
        }
        if (outcome == AttemptOutcome.PASSED) {
            grantThenRunPassCommands(player, exam);
        }
    }

    /** What every ending leaves behind: no saved attempt, a line of history, and the event. */
    private void recordEnd(@NotNull ExamAttempt attempt, @NotNull Instant started, @NotNull AttemptOutcome outcome) {
        this.saved.delete(attempt.playerId());
        this.history.record(new AttemptRecord(attempt.playerId(), attempt.examId(), outcome, attempt.score() * 100, started,
                this.clock.get()));
        this.events.conclude(attempt, outcome);
    }

    /** Pass commands such as a Discord role sync must see the new groups, so they wait for the rewards. */
    private void grantThenRunPassCommands(@NotNull UUID player, @NotNull ExamDefinition exam) {
        CompletableFuture<Void> granting;
        try {
            granting = this.rewards.grant(player, RewardPlan.of(exam.id(), exam.rewards()));
        } catch (RuntimeException | LinkageError ex) {
            granting = CompletableFuture.failedFuture(ex);
        }
        this.unfinished.track("granting the rewards of " + exam.id() + " to " + player, granting).handle((ignored, failure) -> {
            if (failure != null) {
                this.logger.log(Level.SEVERE, "Could not grant the rewards of " + exam.id() + " to " + player
                        + "; its pass commands run anyway", failure);
            }
            this.players.runCommands(player, exam.passCommands());
            return null;
        });
    }

    // ---- helpers ----

    /** Gives a fee back. A failure is logged SEVERE: otherwise that money is lost without a trace. */
    private @NotNull CompletableFuture<PaymentResult> refund(@NotNull UUID player, @Nullable String account,
                                                             @NotNull String examId, double fee) {
        String what = fee + " from " + (account == null ? "Exams' account" : account) + " to " + player + " for " + examId;
        EconomyProvider economy = this.economy.get();
        return this.economyCalls.run(economy, "refunding " + what,
                        () -> economy.refund(player, account, fee, "Exam refund: " + examId))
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

    /** The player's open attempt, or null after telling them they have none. */
    private @Nullable Active openOrTell(@NotNull UUID player) {
        Active open = this.active.get(player);
        if (open == null) {
            send(player, MessageKeys.ANSWER_NOT_TAKING_EXAM);
        }
        return open;
    }

    private void send(@NotNull UUID player, @NotNull String key,
                      @NotNull TagResolver... resolvers) {
        this.players.send(player, this.messages.messageFor(key, resolvers));
    }

    private static @NotNull CompletableFuture<StartResult> done(@NotNull StartResult result) {
        return CompletableFuture.completedFuture(result);
    }
}
