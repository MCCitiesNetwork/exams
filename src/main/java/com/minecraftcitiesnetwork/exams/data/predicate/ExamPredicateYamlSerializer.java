package com.minecraftcitiesnetwork.exams.data.predicate;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ExamPredicateYamlSerializer {

    private static final Pattern KEY_PATTERN = Pattern.compile("(permission|statistics|placeholder)(-\\d+)?");

    public static final ExamPredicateYamlSerializer INSTANCE = new ExamPredicateYamlSerializer();

    private ExamPredicateYamlSerializer() {
    }

    public @NotNull Optional<@NotNull ExamPredicate> deserialize(@NotNull ConfigurationSection section) {
        // Keys may carry a numeric suffix ("placeholder-2") so an exam can hold several predicates of one type.
        final Matcher matcher = KEY_PATTERN.matcher(section.getName());
        if (!matcher.matches()) {
            Bukkit.getLogger().warning("Ignoring unknown predicate '" + section.getCurrentPath()
                    + "'. Expected permission, statistics or placeholder.");
            return Optional.empty();
        }
        try {
            return switch (matcher.group(1)) {
                case "permission" -> Optional.of(new PermissionPredicate(section));
                case "statistics" -> Optional.of(new StatisticsPredicate(section));
                case "placeholder" -> Optional.of(new PlaceholderPredicate(section));
                default -> Optional.empty();
            };
        } catch (IllegalArgumentException e) {
            Bukkit.getLogger().log(Level.WARNING, "Invalid predicate at '" + section.getCurrentPath()
                    + "': " + e.getMessage() + ". The exam will be blocked until this is fixed.");
            return Optional.of(new InvalidPredicate(section.getCurrentPath()));
        }
    }

    public @NotNull Set<ExamPredicate> deserializeAll(@NotNull ConfigurationSection section) {
        final Set<ExamPredicate> set = new LinkedHashSet<>();
        for (String key : section.getKeys(false)) {
            final ConfigurationSection sub = section.getConfigurationSection(key);
            if (sub != null) {
                deserialize(sub).ifPresent(set::add);
            }
        }
        return set;
    }

    public void serialize(@NotNull ConfigurationSection section, @NotNull Collection<ExamPredicate> predicates) {
        // Predicates are held in unordered sets, so sort by content to keep key numbering stable between saves.
        final List<Map.Entry<String, ConfigurationSection>> entries = new ArrayList<>();
        for (final ExamPredicate predicate : predicates) {
            final String key;
            if (predicate instanceof PermissionPredicate) {
                key = "permission";
            } else if (predicate instanceof StatisticsPredicate) {
                key = "statistics";
            } else if (predicate instanceof PlaceholderPredicate) {
                key = "placeholder";
            } else {
                if (!(predicate instanceof InvalidPredicate)) {
                    Bukkit.getLogger().warning("Cannot save unknown predicate type "
                            + predicate.getClass().getName() + "; skipping it.");
                }
                continue;
            }
            final YamlConfiguration scratch = new YamlConfiguration();
            predicate.saveTo(scratch);
            entries.add(Map.entry(key, scratch));
        }
        entries.sort(Comparator
                .comparing((Map.Entry<String, ConfigurationSection> e) -> e.getKey())
                .thenComparing(e -> ((YamlConfiguration) e.getValue()).saveToString()));
        final Map<String, Integer> counts = new HashMap<>();
        for (final Map.Entry<String, ConfigurationSection> entry : entries) {
            final String key = entry.getKey();
            final int count = counts.merge(key, 1, Integer::sum);
            final ConfigurationSection sub = section.createSection(count == 1 ? key : key + "-" + count);
            for (final String path : entry.getValue().getKeys(true)) {
                if (!entry.getValue().isConfigurationSection(path)) {
                    sub.set(path, entry.getValue().get(path));
                }
            }
        }
    }

}
