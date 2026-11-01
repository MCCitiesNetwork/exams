package com.minecraftcitiesnetwork.exams.data;

import com.minecraftcitiesnetwork.exams.data.predicate.ExamPredicate;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class ExamMeta {

    @NotNull
    public static final ExamMeta EMPTY = new ExamMeta("", Collections.emptyList(), Collections.emptySet(), 0.0, false, null);

    @NotNull
    private final String name;

    @NotNull
    private final List<String> need;

    @NotNull
    private final Set<ExamPredicate> examPredicates;

    private final double cost;
    private final double minPassScore;

    private final boolean refundOnCancel;
    private final OfflinePlayer administrator;

    public ExamMeta(
            @NotNull final String name,
            @NotNull final List<String> need,
            @NotNull final Collection<ExamPredicate> examPredicates,
            final double cost,
            final boolean refundOnCancel,
            final OfflinePlayer administrator
    ) {
        this(name, need, examPredicates, cost, 1.0, refundOnCancel, administrator);
    }

    public ExamMeta(
            @NotNull final String name,
            @NotNull final List<String> need,
            @NotNull final Collection<ExamPredicate> examPredicates,
            final double cost,
            final double minPassScore,
            final boolean refundOnCancel,
            final OfflinePlayer administrator
    ) {
        this.name = name;
        this.need = List.copyOf(need);
        this.cost = cost;
        this.minPassScore = minPassScore;
        this.examPredicates = Set.copyOf(examPredicates);
        this.refundOnCancel = refundOnCancel;
        this.administrator = administrator;
    }

    public static @NotNull ExamMetaBuilder builder() {
        return new ExamMetaBuilder();
    }

    @Contract(pure = true)
    public @NotNull String getName() {
        return this.name;
    }

    @Contract(pure = true)
    @Unmodifiable
    public @NotNull List<String> getNeeds() {
        return this.need;
    }

    @Contract(pure = true)
    public double getCost() {
        return cost;
    }

    @Contract(pure = true)
    public double getPassingScorePercentage() {
        return minPassScore;
    }

    @Contract(pure = true)
    @Unmodifiable
    public @NotNull Set<ExamPredicate> getExamPredicates() {
        return this.examPredicates;
    }

    @Contract(pure = true)
    public boolean isRefundOnCancel() {
        return this.refundOnCancel;
    }

    @Contract(pure = true)
    public Optional<OfflinePlayer> administrator() {
        return Optional.ofNullable(this.administrator);
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final ExamMeta examMeta)) return false;
        return Double.compare(cost, examMeta.cost) == 0
                && Double.compare(minPassScore, examMeta.minPassScore) == 0
                && refundOnCancel == examMeta.refundOnCancel
                && Objects.equals(name, examMeta.name)
                && Objects.equals(need, examMeta.need)
                && Objects.equals(examPredicates, examMeta.examPredicates)
                && Objects.equals(administrator, examMeta.administrator);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, need, examPredicates, cost, minPassScore, refundOnCancel, administrator);
    }

    // FIXME add the exam predicates
    @Override
    public String toString() {
        return String.format("ExamMeta['%s', cost: %s, requirement: %s]", this.name, this.cost, this.need);
    }

}
