package com.minecraftcitiesnetwork.exams.yaml;

import com.minecraftcitiesnetwork.exams.data.ExamFactory;
import com.minecraftcitiesnetwork.exams.data.FormData;
import com.google.inject.Inject;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class YamlReaderFormData implements YamlReader<FormData> {

    @Inject
    private ExamFactory examFactory;

    @NotNull
    @Override
    public Optional<FormData> read(@Nullable final ConfigurationSection yaml) {
        final FormData formData = examFactory.formDataBuilder()
                .prompt(string(yaml, "question.prompt").orElse(null))
                .choice(string(yaml, "question.choice").orElse(null))
                .footer(string(yaml, "question.footer").orElse(null))
                .build();
        return Optional.of(formData);
    }

}
