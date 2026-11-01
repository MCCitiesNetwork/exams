package com.minecraftcitiesnetwork.exams.configuration;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;

public final class GlobalSettings {

    private static final Pattern HEX_PATTERN = Pattern.compile("#[0-9A-F]{6}", Pattern.CASE_INSENSITIVE);

    private int deleteSignMaxDistance;
    private String defaultLanguage;
    private TextColor defaultMessageColor;

    private boolean delayExamCancellationOnDisconnect;


    public void load(@NotNull ConfigurationSection configuration) {
        this.defaultLanguage = configuration.getString("default-lang", "en_US");
        this.deleteSignMaxDistance = configuration.getInt("del-signPosition-max-distance", 5);
        final String rawMessageColor = configuration.getString("default-message-color", "BLUE");
        if (HEX_PATTERN.matcher(rawMessageColor).find()) {
            this.defaultMessageColor = TextColor.fromHexString(rawMessageColor);
        }
        if (this.defaultMessageColor == null) {
            TextColor textColor = NamedTextColor.NAMES.value(rawMessageColor);
            this.defaultMessageColor = textColor == null ? NamedTextColor.BLUE : textColor;
        }
        this.delayExamCancellationOnDisconnect = configuration.getBoolean("delay-exam-cancellation-on-disconnect", false);
    }

    public int deleteSignMaxDistance() {
        return this.deleteSignMaxDistance;
    }

    public String defaultLanguage() {
        return this.defaultLanguage;
    }

    public @NotNull TextColor defaultMessageColor() {
        return this.defaultMessageColor;
    }

    public boolean delayExamCancellationOnDisconnect() {
        return this.delayExamCancellationOnDisconnect;
    }
}
