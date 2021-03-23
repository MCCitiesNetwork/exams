package codes.bronze.mc.exams.yaml;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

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
    default Optional<Double> numDouble(@Nullable final ConfigurationSection yaml, @NotNull final String path) {
        return Optional.ofNullable(yaml).map(section -> section.getDouble(path));
    }

}
