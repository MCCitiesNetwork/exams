package codes.bronze.mc.exams.yaml;

import codes.bronze.mc.exams.data.ExamMeta;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Optional;

public final class YamlReaderExamMeta implements YamlReader<ExamMeta> {

    public static final YamlReader<ExamMeta> INSTANCE = new YamlReaderExamMeta();


    @NotNull
    @Override
    public Optional<ExamMeta> read(@Nullable final ConfigurationSection yaml) {
        if (yaml == null) {
            return Optional.empty();
        }
        final ExamMeta meta = ExamMeta.builder()
                .name(string(yaml, "name").orElse(""))
                .need(stringList(yaml, "need").orElse(Collections.emptyList()))
                .cost(numDouble(yaml, "cost").orElse(0.0))
                .minPassScore(numPercentage(yaml, "min_pass_score").orElse(100))
                .build();
        return Optional.of(meta);
    }

}
