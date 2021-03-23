package codes.bronze.mc.exams.hook;

import codes.bronze.mc.exams.base.State;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

public final class Replacer implements State {

    @NotNull
    private final List<BiFunction<OfflinePlayer, String, String>> replacers = new ArrayList<>();


    @Override
    public void load() {
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            replacers.add(me.clip.placeholderapi.PlaceholderAPI::setPlaceholders);
        }

        if (Bukkit.getPluginManager().isPluginEnabled("MVdWPlaceholderAPI")) {
            replacers.add(be.maximvdw.placeholderapi.PlaceholderAPI::replacePlaceholders);
        }
    }

    @Override
    public void kill() {
        replacers.clear();
    }


    @NotNull
    public String set(@Nullable final OfflinePlayer player, @NotNull final String text) {
        return replacers.stream().reduce(text, (next, func) -> func.apply(player, next), String::concat);
    }

}
