package codes.bronze.mc.exams.data;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class ExamMeta {

    public static @NotNull ExamMetaBuilder builder() {
        return new ExamMetaBuilder();
    }

    @NotNull
    public static final ExamMeta EMPTY = new ExamMeta("", Collections.emptyList(), 0.0);


    @NotNull
    private final String name;
    @NotNull
    private final List<String> need;
    private final double cost;
    private final double minPassScore;

    public ExamMeta(@NotNull final String name, @NotNull final List<String> need, final double cost) {
        this(name, need, cost, 1.0);
    }

    public ExamMeta(@NotNull final String name, @NotNull final List<String> need, final double cost, final double minPassScore) {
        this.name = name;
        this.need = need;
        this.cost = cost;
        this.minPassScore = minPassScore;
    }


    @NotNull
    @Contract(pure = true)
    public String getName() {
        return this.name;
    }

    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<String> getNeeds() {
        return Collections.unmodifiableList(this.need);
    }

    @Contract(pure = true)
    public double getCost() {
        return cost;
    }

    @Contract(pure = true)
    public double getPassingScorePercentage() {
        return minPassScore;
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
        return this.cost == that.cost && this.name.equals(that.name) && this.need.equals(that.need);
    }

    @Override
    public String toString() {
        return String.format("ExamMeta['%s', cost: %s, requirement: %s]", this.name, this.cost, this.need);
    }

}
