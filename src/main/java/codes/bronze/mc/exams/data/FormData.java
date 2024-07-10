package codes.bronze.mc.exams.data;

import codes.bronze.mc.exams.hook.Replacer;
import com.google.inject.Inject;
import com.google.inject.assistedinject.Assisted;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public final class FormData {

    @Nullable
    private final String header;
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
            @Nullable @Assisted("header") final String header,
            @Nullable @Assisted("prompt") final String prompt,
            @Nullable @Assisted("choice") final String choice,
            @Nullable @Assisted("footer") final String footer
    ) {
        this.header = header;
        this.prompt = prompt;
        this.choice = choice;
        this.footer = footer;
    }


    @Nullable
    @Contract(pure = true)
    public String getHeader() {
        return header;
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


    public void send(@NotNull final Player player, @NotNull final Question question, final int index, final int count) {
        final Component message = format(player, question, index, count);
        player.sendMessage(message);
    }

    public Component format(
            @NotNull final OfflinePlayer player,
            @NotNull final Question question,
            final int index,
            final int count
    ) {

        final TextComponent.Builder builder = Component.text();
        final LegacyComponentSerializer componentSerializer = LegacyComponentSerializer.legacyAmpersand();

        if (this.header != null) {
            final String raw = this.header
                    .replace("{question_index}", String.valueOf(index + 1))
                    .replace("{question_count}", String.valueOf(count));
            final String processed = replacer.set(player, raw);

            final Component headerComponent = componentSerializer.deserialize(processed);
            builder.append(headerComponent);
            if (this.prompt != null || this.choice != null || this.footer != null) {
                builder.append(Component.newline());
            }
        }

        if (this.prompt != null) {
            final String raw = this.prompt.replace("{question_prompt}", question.getQuestion());
            final String processed = replacer.set(player, raw);
            final Component promptComponent = componentSerializer.deserialize(processed);
            builder.append(promptComponent);
            if (this.choice != null || this.footer != null) {
                builder.append(Component.newline());
            }
        }

        if (this.choice != null) {
            char letter = 'A';

            final List<String> questionResponse = question.getResponse();
            for (int i = 0; i < questionResponse.size(); i++) {
                final String response = questionResponse.get(i);
                final String raw = this.choice
                        .replace("{choice_letter}", String.valueOf(letter))
                        .replace("{choice_text}", response);
                final Component component = componentSerializer.deserialize(raw);
                final ClickEvent clickEvent = ClickEvent.clickEvent(ClickEvent.Action.RUN_COMMAND, "/exams answer " + letter);
                builder.append(component.clickEvent(clickEvent));

                if (i < questionResponse.size() - 1) {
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
            final Component footerComponent = componentSerializer.deserialize(this.footer);
            builder.append(footerComponent);
        }
        return builder.build();
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.header, this.prompt, this.choice, this.footer);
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
        return Objects.equals(this.header, that.header) && Objects.equals(this.prompt, that.prompt) && Objects.equals(
                this.choice,
                that.choice
        )
                && Objects.equals(this.footer, that.footer);
    }

}
