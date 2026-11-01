package com.minecraftcitiesnetwork.exams.yaml;

import com.minecraftcitiesnetwork.exams.data.Question;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class YamlReaderQuestion implements YamlReader<Question> {

    public static final YamlReader<Question> INSTANCE = new YamlReaderQuestion();


    @NotNull
    @Override
    public Optional<Question> read(@Nullable final ConfigurationSection yaml) {
        return string(yaml, "question")
                .flatMap(question -> section(yaml, "response")
                        .flatMap(this::readResponse)
                        .map(response -> Question.of(question, response)));
    }


    private Optional<List<String>> readResponse(@NotNull final ConfigurationSection section) {
        final Set<String> keys = section.getKeys(false);
        if (keys.isEmpty()) {
            return Optional.empty();
        }

        final List<String> response = new ArrayList<>(keys.size());

        for (final String index : keys) {
            string(section, index).ifPresent(response::add);
        }

        return Optional.of(response);
    }

}
