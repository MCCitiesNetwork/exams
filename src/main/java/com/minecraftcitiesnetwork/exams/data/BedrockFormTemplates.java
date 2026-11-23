package com.minecraftcitiesnetwork.exams.data;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * MiniMessage templates for the native form shown to Bedrock players.
 *
 * <p>Every value has a default in code, because config files from older versions have no
 * {@code forms.bedrock-question} section.</p>
 *
 * @param title           form title; placeholders {exam_name}, {question_index}, {question_count}
 * @param prompt          the question; placeholder {question_prompt}
 * @param choice          one answer line in the form body, used only when the answers do not fit on
 *                        the buttons; placeholders {choice_letter}, {choice_text}
 * @param button          one answer button; placeholders {choice_letter}, {choice_text}
 * @param footer          text below the question, or null for none
 * @param buttonMaxLength longest button label, in visible characters, that still goes on a button
 */
public record BedrockFormTemplates(
        @NotNull String title,
        @NotNull String prompt,
        @NotNull String choice,
        @NotNull String button,
        @Nullable String footer,
        int buttonMaxLength
) {

    @NotNull
    public static final BedrockFormTemplates DEFAULT = new BedrockFormTemplates(
            "{exam_name} {question_index}/{question_count}",
            "<yellow>{question_prompt}",
            "<gold>{choice_letter}</gold> <dark_gray>»</dark_gray> <white>{choice_text}",
            "{choice_letter} » {choice_text}",
            "<gray>Close this form to pause. Reopen it with /exams show",
            60
    );

    /**
     * Reads the {@code forms.bedrock-question} section. A missing section or key keeps its default.
     */
    @NotNull
    public static BedrockFormTemplates fromConfig(@Nullable final ConfigurationSection yaml) {
        if (yaml == null) {
            return DEFAULT;
        }
        final int configuredLength = yaml.getInt("button-max-length", DEFAULT.buttonMaxLength());
        return new BedrockFormTemplates(
                yaml.getString("title", DEFAULT.title()),
                yaml.getString("prompt", DEFAULT.prompt()),
                yaml.getString("choice", DEFAULT.choice()),
                yaml.getString("button", DEFAULT.button()),
                yaml.getString("footer", DEFAULT.footer()),
                configuredLength >= 1 ? configuredLength : DEFAULT.buttonMaxLength()
        );
    }

}
