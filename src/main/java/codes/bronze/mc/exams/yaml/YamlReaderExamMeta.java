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
        return Optional.of(new ExamMeta(string(yaml, "name").orElse(""), stringList(yaml, "need").orElse(Collections.emptyList()),
            numDouble(yaml, "cost").orElse(0.0)));
    }

}
