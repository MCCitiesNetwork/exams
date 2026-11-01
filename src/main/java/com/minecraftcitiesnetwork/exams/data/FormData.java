package com.minecraftcitiesnetwork.exams.data;

import com.minecraftcitiesnetwork.exams.hook.Replacer;
import com.google.inject.Inject;
import com.google.inject.assistedinject.Assisted;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public final class FormData {

    @Nullable
    private final String prompt;
    @Nullable
    private final String choice;
    @Nullable
    private final String footer;

    @Inject
    private Replacer replacer;


    @Inject
    @Contract(pure = true)
    FormData(
            @Nullable @Assisted("prompt") final String prompt,
            @Nullable @Assisted("choice") final String choice,
            @Nullable @Assisted("footer") final String footer
    ) {
        this.prompt = prompt;
        this.choice = choice;
        this.footer = footer;
    }


    @Nullable
    @Contract(pure = true)
    public String getPrompt() {
        return prompt;
    }

    @Nullable
    @Contract(pure = true)
    public String getChoice() {
        return choice;
    }

    @Nullable
    @Contract(pure = true)
    public String getFooter() {
        return footer;
    }

    /**
     * Builds dialog body with only the question prompt and choice lines (no header/footer).
     * Use when the dialog title already shows "Question X / Y".
     */
    @NotNull
    public Component formatBodyForDialogMinimal(
            @NotNull final OfflinePlayer player,
            @NotNull final Question question
    ) {
        final TextComponent.Builder builder = Component.text();
        final MiniMessage miniMessage = MiniMessage.miniMessage();

        if (this.prompt != null) {
            final String raw = this.prompt.replace("{question_prompt}", question.getQuestion());
            final String processed = replacer.set(player, raw);
            builder.append(miniMessage.deserialize(processed));
            if (this.choice != null || this.footer != null) {
                builder.append(Component.newline());
            }
        }

        if (this.choice != null) {
            char letter = 'A';
            for (int i = 0; i < question.getResponse().size(); i++) {
                final String response = question.getResponse().get(i);
                final String raw = this.choice
                        .replace("{choice_letter}", String.valueOf(letter))
                        .replace("{choice_text}", response);
                final String processed = replacer.set(player, raw);
                builder.append(miniMessage.deserialize(processed));
                if (i < question.getResponse().size() - 1) {
                    builder.append(Component.newline());
                }
                if (++letter > 'Z') {
                    break;
                }
            }
            if (this.footer != null) {
                builder.append(Component.newline());
            }
        }

        if (this.footer != null) {
            builder.append(miniMessage.deserialize(replacer.set(player, this.footer)));
        }
        return builder.build();
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.prompt, this.choice, this.footer);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FormData)) {
            return false;
        }

        final FormData that = (FormData) o;
        return Objects.equals(this.prompt, that.prompt) && Objects.equals(
                this.choice,
                that.choice
        )
                && Objects.equals(this.footer, that.footer);
    }

}
