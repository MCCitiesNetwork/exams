package codes.bronze.mc.exams.yaml;

import codes.bronze.mc.exams.data.FormData;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class YamlReaderFormData implements YamlReader<FormData> {

    public static final YamlReader<FormData> INSTANCE = new YamlReaderFormData();


    @NotNull
    @Override
    public Optional<FormData> read(@Nullable final ConfigurationSection yaml) {
        return Optional.of(new FormData(string(yaml, "question.header").orElse(null),
                string(yaml, "question.prompt").orElse(null),
                string(yaml, "question.choice").orElse(null),
                string(yaml, "question.footer").orElse(null)
        ));
    }

}
