package codes.bronze.mc.exams.configuration;

import codes.bronze.mc.exams.util.TextUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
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
    private Component signsHeader;

    private boolean delayExamCancellationOnDisconnect;


    public void load(@NotNull ConfigurationSection configuration) {
        this.defaultLanguage = configuration.getString("default-lang", "en_US");
        final String rawHeader = configuration.getString("signs-header", "&8&l[&f&lExam&8&l]");
        if (TextUtil.isLegacy(rawHeader)) {
            signsHeader = LegacyComponentSerializer.legacyAmpersand().deserialize(rawHeader);
        } else {
            signsHeader = MiniMessage.miniMessage().deserialize(rawHeader);
        }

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

    public @Nullable Component signsHeader() {
        return this.signsHeader;
    }

    public @NotNull Component signsHeader(@NotNull Component def) {
        if (this.signsHeader == null) {
            return def;
        }
        return this.signsHeader;
    }

    public boolean delayExamCancellationOnDisconnect() {
        return this.delayExamCancellationOnDisconnect;
    }
}
