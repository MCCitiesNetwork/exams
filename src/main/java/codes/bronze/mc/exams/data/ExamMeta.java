package codes.bronze.mc.exams.data;

import codes.bronze.mc.exams.data.predicate.ExamPredicate;
import org.checkerframework.checker.units.qual.A;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class ExamMeta {

    @NotNull
    public static final ExamMeta EMPTY = new ExamMeta("", Collections.emptyList(), Collections.emptySet(), 0.0);

    @NotNull
    private final String name;

    @NotNull
    private final List<String> need;

    @NotNull
    private final Set<ExamPredicate> examPredicates;

    private final double cost;
    private final double minPassScore;

    public ExamMeta(@NotNull final String name,
                    @NotNull final List<String> need,
                    @NotNull final Collection<ExamPredicate> examPredicates,
                    final double cost) {
        this(name, need, examPredicates, cost, 1.0);
    }

    public ExamMeta(@NotNull final String name,
                    @NotNull final List<String> need,
                    @NotNull final Collection<ExamPredicate> examPredicates,
                    final double cost,
                    final double minPassScore) {
        this.name = name;
        this.need = Collections.unmodifiableList(new ArrayList<>(need));
        this.cost = cost;
        this.minPassScore = minPassScore;
        this.examPredicates = Collections.unmodifiableSet(new HashSet<>(examPredicates));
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

    @Override
    public int hashCode() {
        return Objects.hash(this.name, this.need, this.cost);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ExamMeta)) {
            return false;
        }

        final ExamMeta that = (ExamMeta) o;
        return this.cost == that.cost
                && this.name.equals(that.name)
                && this.need.equals(that.need)
                && this.examPredicates.equals(that.examPredicates);
    }

    // FIXME add the exam predicates
    @Override
    public String toString() {
        return String.format("ExamMeta['%s', cost: %s, requirement: %s]", this.name, this.cost, this.need);
    }

}
