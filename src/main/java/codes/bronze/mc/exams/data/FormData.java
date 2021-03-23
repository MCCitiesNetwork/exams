package codes.bronze.mc.exams.data;

import codes.bronze.mc.exams.ExamsPlugin;
import codes.bronze.mc.exams.util.Colors;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.TextComponent;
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


    @Contract(pure = true)
    public FormData(
            @Nullable final String header,
            @Nullable final String prompt,
            @Nullable final String choice,
            @Nullable final String footer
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


    public void send(
            @NotNull final Player player, @NotNull final ExamsPlugin plugin, @NotNull final Question question, final int index,
            final int count
    ) {
        player.spigot().sendMessage(format(player, plugin, question, index, count));
    }

    // dear god in heaven forgive me for what Java has forced me to write.
    public BaseComponent[] format(
            @NotNull final OfflinePlayer player, @NotNull final ExamsPlugin plugin, @NotNull final Question question,
            final int index, final int count
    ) {
        final ComponentBuilder builder = new ComponentBuilder();

        if (this.header != null) {
            builder.append(component(plugin, player,
                    this.header
                            .replace("{question_index}", String.valueOf(index + 1))
                            .replace("{question_count}", String.valueOf(count))
            ));

            if (this.prompt != null || this.choice != null || this.footer != null) {
                builder.append("\n", ComponentBuilder.FormatRetention.NONE);
            }
        }

        if (this.prompt != null) {
            builder.append(component(plugin, player, this.prompt.replace("{question_prompt}", question.getQuestion())));

            if (this.choice != null || this.footer != null) {
                builder.append("\n", ComponentBuilder.FormatRetention.NONE);
            }
        }

        if (this.choice != null) {
            char letter = 'A';

            final List<String> questionResponse = question.getResponse();
            for (int i = 0; i < questionResponse.size(); i++) {
                final String response = questionResponse.get(i);


                final TextComponent component =
                        component(
                                plugin,
                                player,
                                this.choice.replace("{choice_letter}", String.valueOf(letter)).replace("{choice_text}", response)
                        );
                component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/exam " + letter));


                builder.append(component);

                if (i < questionResponse.size() - 1) {
                    builder.append("\n", ComponentBuilder.FormatRetention.NONE);
                }

                if (++letter > 'Z') {
                    break;
                }
            }

            if (this.footer != null) {
                builder.append("\n", ComponentBuilder.FormatRetention.NONE);
            }
        }

        if (this.footer != null) {
            builder.append(component(plugin, player, this.footer));
        }

        return builder.create();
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

    private TextComponent component(
            @NotNull final ExamsPlugin plugin,
            @Nullable final OfflinePlayer player,
            @NotNull final String text
    ) {
        return new TextComponent(TextComponent.fromLegacyText(Colors.color(plugin.getReplacer().set(player, text))));
    }

}
