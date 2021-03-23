package codes.bronze.mc.exams.data;

import codes.bronze.mc.exams.util.BlockPosition;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

public final class SignData {

    public final @NotNull BlockPosition sign;
    public final @NotNull String exam;


    public SignData(@NotNull final BlockPosition sign, @NotNull final String exam) {
        this.sign = sign;
        this.exam = exam;
    }

    public SignData(@NotNull final Map.Entry<BlockPosition, String> entry) {
        this(entry.getKey(), entry.getValue());
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.sign, this.exam);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SignData)) {
            return false;
        }

        final SignData that = (SignData) o;
        return Objects.equals(this.sign, that.sign) && Objects.equals(this.exam, that.exam);
    }

}
