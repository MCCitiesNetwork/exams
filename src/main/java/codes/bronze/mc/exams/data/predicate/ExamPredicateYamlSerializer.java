package codes.bronze.mc.exams.data.predicate;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public class ExamPredicateYamlSerializer {

    public static final ExamPredicateYamlSerializer INSTANCE = new ExamPredicateYamlSerializer();

    private ExamPredicateYamlSerializer() {
    }

    public @NotNull Optional<@NotNull ExamPredicate> deserialize(@NotNull ConfigurationSection section) {
        final String name = section.getName();
        final ExamPredicate examPredicate;
        switch (name) {
            case "permission":
                examPredicate = new PermissionPredicate(section);
                break;
            case "statistics":
                examPredicate = new StatisticsPredicate(section);
                break;
            default:
                examPredicate = null;
        }
        return Optional.ofNullable(examPredicate);
    }

    public @NotNull Set<ExamPredicate> deserializeAll(@NotNull ConfigurationSection section) {
        final Set<ExamPredicate> set = new HashSet<>();
        for (String key : section.getKeys(false)) {
            final ConfigurationSection sub = section.getConfigurationSection(key);
            // assert sub != null;
            deserialize(sub).ifPresent(set::add);
        }
        return set;
    }

    public void serialize(@NotNull ConfigurationSection section, @NotNull Collection<ExamPredicate> predicates) {
        for (final ExamPredicate predicate : predicates) {
            final String key;
            if (predicate instanceof PermissionPredicate) {
                key = "permission";
            } else if (predicate instanceof StatisticsPredicate) {
                key = "statistics";
            } else {
                // FIXME log warning
                key = predicate.getClass().getCanonicalName();
            }
            final ConfigurationSection sub = section.createSection(key);
            predicate.saveTo(sub);
        }
    }

}
