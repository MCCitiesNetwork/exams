package codes.bronze.mc.exams.configuration;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;

public final class GlobalSettings {

    private int deleteSignMaxDistance;
    private String defaultLanguage;
    private String signsHeader;

    public GlobalSettings(@NotNull ConfigurationSection configuration) {
       load(configuration);
    }

    public void load(@NotNull ConfigurationSection configuration) {
        this.defaultLanguage = configuration.getString("default-lang", "en_US");
        this.signsHeader = configuration.getString("signs-header", "&8&l[&f&lExam&8&l]");
        this.deleteSignMaxDistance = configuration.getInt("del-sign-max-distance", 5);
    }

    public int deleteSignMaxDistance() {
        return this.deleteSignMaxDistance;
    }

    public String defaultLanguage() {
        return this.defaultLanguage;
    }

    public String signsHeader() {
        return this.signsHeader;
    }

    public @NotNull String signsHeader(@NotNull String def) {
        if (this.signsHeader == null) {
            return def;
        }
        return this.signsHeader;
    }

}
