package codes.bronze.mc.exams.yaml;

import codes.bronze.mc.exams.data.ExamFactory;
import codes.bronze.mc.exams.data.FormData;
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
                .header(string(yaml, "question.header").orElse(null))
                .prompt(string(yaml, "question.prompt").orElse(null))
                .choice(string(yaml, "question.choice").orElse(null))
                .footer(string(yaml, "question.footer").orElse(null))
                .build();
        return Optional.of(formData);
    }

}
