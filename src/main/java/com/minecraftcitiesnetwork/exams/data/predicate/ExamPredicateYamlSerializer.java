package com.minecraftcitiesnetwork.exams.data.predicate;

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
        return switch (name) {
            case "permission" -> Optional.of(new PermissionPredicate(section));
            case "statistics" -> Optional.of(new StatisticsPredicate(section));
            default -> Optional.empty();
        };
    }

    public @NotNull Set<ExamPredicate> deserializeAll(@NotNull ConfigurationSection section) {
        final Set<ExamPredicate> set = new HashSet<>();
        for (String key : section.getKeys(false)) {
            final ConfigurationSection sub = section.getConfigurationSection(key);
            if (sub != null) {
                deserialize(sub).ifPresent(set::add);
            }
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
