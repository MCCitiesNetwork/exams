package com.minecraftcitiesnetwork.exams.yaml;

import com.minecraftcitiesnetwork.exams.data.ExamMeta;
import com.minecraftcitiesnetwork.exams.data.predicate.ExamPredicate;
import com.minecraftcitiesnetwork.exams.data.predicate.ExamPredicateYamlSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;

public final class YamlReaderExamMeta implements YamlReader<ExamMeta> {

    public static final YamlReader<ExamMeta> INSTANCE = new YamlReaderExamMeta();


    @NotNull
    @Override
    public Optional<ExamMeta> read(@Nullable final ConfigurationSection yaml) {
        if (yaml == null) {
            return Optional.empty();
        }
        final Set<ExamPredicate> predicates = section(yaml, "predicates")
                .map(ExamPredicateYamlSerializer.INSTANCE::deserializeAll)
                .orElse(Collections.emptySet());

        String rawAdministrator = yaml.getString("administrator");

        final ExamMeta meta = ExamMeta.builder()
                .name(string(yaml, "name").orElse(""))
                .need(stringList(yaml, "need").orElse(Collections.emptyList()))
                .cost(numDouble(yaml, "cost").orElse(0.0))
                .minPassScore(numPercentage(yaml, "min_pass_score").orElse(100))
                .examPredicates(predicates)
                .refundedOnCancel(yaml.getBoolean("refund-on-cancel", false))
                .administrator(rawAdministrator == null ? null : Bukkit.getOfflinePlayer(rawAdministrator))
                .build();
        return Optional.of(meta);

    }

}
