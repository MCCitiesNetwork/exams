package codes.bronze.mc.exams.data.predicate;

import codes.bronze.mc.exams.util.TextUtil;
import com.google.inject.assistedinject.Assisted;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PermissionPredicate implements ExamPredicate {

    private static final String KEY_REQUIRED_NODES = "required-nodes";
    private static final String KEY_INCLUSIVE = "inclusive";
    private static final String KEY_ERROR_MESSAGE = "error-message";

    public final Set<String> requiredNodes;
    public final boolean inclusive;
    public final Component errorMessage;

    public PermissionPredicate(@NotNull ConfigurationSection configurationSection) {
        final List<String> rawNodes = configurationSection.getStringList(KEY_REQUIRED_NODES);
        if (rawNodes.isEmpty()) {
            this.requiredNodes = Collections.emptySet();
        } else {
            this.requiredNodes = Collections.unmodifiableSet(new HashSet<>(rawNodes));
        }
        this.inclusive = configurationSection.getBoolean(KEY_INCLUSIVE, false);
        final String rawMessage = configurationSection.getString(KEY_ERROR_MESSAGE);
        if (rawMessage == null) {
            this.errorMessage = Component.empty();
        } else if (TextUtil.isLegacy(rawMessage)) {
            this.errorMessage = LegacyComponentSerializer.legacyAmpersand().deserialize(rawMessage);
        } else {
            this.errorMessage = MiniMessage.miniMessage().deserialize(rawMessage);
        }
    }

    public PermissionPredicate(
            @Assisted @NotNull Collection<String> requiredNodes,
            @NotNull Component errorMessage,
            @Assisted boolean inclusive
    ) {
        this.requiredNodes = Collections.unmodifiableSet(new HashSet<>(requiredNodes));
        this.inclusive = inclusive;
        this.errorMessage = errorMessage;
    }

    @Override
    public boolean test(@NotNull final Player player) {
        if (this.inclusive) {
            for (final String perm : this.requiredNodes) {
                if (!player.hasPermission(perm)) {
                    return false;
                }
            }
            return true;
        } else {
            for (final String perm : this.requiredNodes) {
                if (player.hasPermission(perm)) {
                    return true;
                }
            }
            return false;
        }

    }

    @Override
    public @NotNull Component errorMessage() {
        return this.errorMessage;
    }

    @Override
    public @NotNull Component errorMessage(@NotNull final Player player) {
        return this.errorMessage;
    }

    @Override
    public void saveTo(@NotNull ConfigurationSection section) {
        section.set(KEY_INCLUSIVE, this.inclusive);
        section.set(KEY_REQUIRED_NODES, new ArrayList<>(this.requiredNodes));
        section.set(KEY_ERROR_MESSAGE, MiniMessage.miniMessage().serialize(this.errorMessage));
    }

    @Override
    public int hashCode() {
        int result = requiredNodes.hashCode();
        result = 31 * result + (inclusive ? 1 : 0);
        return result;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }

        PermissionPredicate that = (PermissionPredicate) o;

        if (inclusive != that.inclusive) {
            return false;
        }
        return requiredNodes.equals(that.requiredNodes);
    }

    @Override
    public String toString() {
        return "PermissionPredicate{" +
                "requiredNodes=" + requiredNodes +
                ", inclusive=" + inclusive +
                '}';
    }

}
