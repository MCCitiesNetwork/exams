package com.minecraftcitiesnetwork.exams.yaml;

import com.minecraftcitiesnetwork.exams.data.ExamData;
import com.minecraftcitiesnetwork.exams.data.ExamMeta;
import com.minecraftcitiesnetwork.exams.data.Question;
import com.google.common.primitives.Ints;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class YamlReaderExamData implements YamlReader<ExamData> {

    @NotNull
    public static final YamlReader<ExamData> INSTANCE = new YamlReaderExamData();


    @NotNull
    @Override
    public Optional<ExamData> read(@Nullable final ConfigurationSection yaml) {
        if (yaml == null) {
            return Optional.empty();
        }
        final ExamData examData = ExamData.builder()
                .name(yaml.getName())
                .metadata(section(yaml, "meta").flatMap(YamlReaderExamMeta.INSTANCE::read).orElse(ExamMeta.EMPTY))
                .passCmds(stringList(yaml, "pass_cmds").orElse(Collections.emptyList()))
                .takeCmds(stringList(yaml, "take_cmds").orElse(Collections.emptyList()))
                .responses(section(yaml, "responses").flatMap(this::readResponses).orElse(Collections.emptyList()))
                .questions(section(yaml, "questions").flatMap(this::readQuestions).orElse(Collections.emptyList()))
                .build();
        return Optional.of(examData);
    }


    private Optional<List<Integer>> readResponses(@NotNull final ConfigurationSection section) {
        final Set<String> keys = section.getKeys(false);
        if (keys.isEmpty()) {
            return Optional.empty();
        }

        final List<Integer> responses = new ArrayList<>(keys.size());

        for (final String index : keys) {
            //noinspection UnstableApiUsage
            final Optional<Integer> response = string(section, index).map(Ints::tryParse);
            if (!response.isPresent()) {
                throw new IllegalStateException("failed to read response index at key: " + index);
            }

            responses.add(response.get());
        }

        return Optional.of(responses);
    }

    private Optional<List<Question>> readQuestions(@NotNull final ConfigurationSection section) {
        final Set<String> keys = section.getKeys(false);
        if (keys.isEmpty()) {
            return Optional.empty();
        }

        final List<Question> questions = new ArrayList<>(keys.size());

        for (final String path : keys) {
            final Optional<Question> question = section(section, path).flatMap(YamlReaderQuestion.INSTANCE::read);
            if (!question.isPresent()) {
                throw new IllegalStateException("failed to read question value at key: " + path);
            }

            questions.add(question.get());
        }

        return Optional.of(questions);
    }

}
