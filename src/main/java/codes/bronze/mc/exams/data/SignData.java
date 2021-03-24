package codes.bronze.mc.exams.data;

import codes.bronze.mc.exams.util.BlockPosition;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Objects;

public final class SignData {

    public final @NotNull BlockPosition signPosition;
    public final @NotNull String examName;


    public SignData(@NotNull final BlockPosition signPosition, @NotNull final String examName) {
        this.signPosition = signPosition;
        this.examName = examName;
    }

    public SignData(@NotNull final Map.Entry<BlockPosition, String> entry) {
        this(entry.getKey(), entry.getValue());
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.signPosition, this.examName);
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
        return Objects.equals(this.signPosition, that.signPosition) && Objects.equals(this.examName, that.examName);
    }

}
