package com.minecraftcitiesnetwork.exams.data;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BedrockFormTemplatesTest {

    @Test
    void missingSectionGivesTheDefaults() {
        assertEquals(BedrockFormTemplates.DEFAULT, BedrockFormTemplates.fromConfig(null));
    }

    @Test
    void configuredValuesReplaceTheDefaultsAndMissingKeysKeepThem() {
        final YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("prompt", "<red>{question_prompt}");
        yaml.set("button-max-length", 25);

        final BedrockFormTemplates templates = BedrockFormTemplates.fromConfig(yaml);

        assertEquals("<red>{question_prompt}", templates.prompt());
        assertEquals(25, templates.buttonMaxLength());
        assertEquals(BedrockFormTemplates.DEFAULT.title(), templates.title());
        assertEquals(BedrockFormTemplates.DEFAULT.button(), templates.button());
    }

    @Test
    void buttonLimitBelowOneFallsBackToTheDefault() {
        final YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("button-max-length", 0);

        assertEquals(
                BedrockFormTemplates.DEFAULT.buttonMaxLength(),
                BedrockFormTemplates.fromConfig(yaml).buttonMaxLength()
        );
    }

}
