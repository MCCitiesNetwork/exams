package codes.bronze.mc.exams.yaml;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.NumberFormat;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

public interface YamlReader<T> {

    @NotNull Optional<T> read(@Nullable final ConfigurationSection yaml);


    @NotNull
    default Optional<String> string(@Nullable final ConfigurationSection yaml, @NotNull final String path) {
        return Optional.ofNullable(yaml).map(section -> section.getString(path));
    }

    @NotNull
    default Optional<List<String>> stringList(@Nullable final ConfigurationSection yaml, @NotNull final String path) {
        return Optional.ofNullable(yaml).map(section -> section.getStringList(path));
    }

    @NotNull
    default Optional<ConfigurationSection> section(@Nullable final ConfigurationSection yaml, @NotNull final String path) {
        return Optional.ofNullable(yaml).map(section -> section.getConfigurationSection(path));
    }

    @NotNull
    default OptionalDouble numDouble(@Nullable final ConfigurationSection yaml, @NotNull final String path) {
        if (yaml == null) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(yaml.getDouble(path));
    }

    default OptionalDouble numPercentage(@Nullable final ConfigurationSection yaml, @NotNull final String path) {
        if (yaml == null) {
            return OptionalDouble.empty();
        }
        final String raw = yaml.getString(path);
        if (raw == null || raw.isEmpty()) {
            return OptionalDouble.empty();
        }
        final String rawNumber;
        if (raw.endsWith("%")) {
            rawNumber = raw.substring(0, raw.length() - 1);
        } else {
            rawNumber = raw;
        }
        try {
            double percentage = Double.parseDouble(rawNumber);
            return OptionalDouble.of(percentage);
        } catch (NumberFormatException ex) {
            return OptionalDouble.empty();
        }
    }

}
