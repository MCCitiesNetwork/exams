package com.minecraftcitiesnetwork.exams.paper.i18n;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

/** The messages.yml that is shipped. */
public final class TestMessages {

    private TestMessages() {
    }

    public static @NotNull ConfigurationNode node() throws ConfigurateException {
        return YamlConfigurationLoader.builder().path(Path.of("src/main/resources/messages.yml")).build().load();
    }

    public static @NotNull MessageContainer shipped() {
        try {
            MessageContainer messages = new MessageContainer();
            messages.load(node());
            return messages;
        } catch (ConfigurateException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Every dotted key, without the prefix. */
    static @NotNull Set<String> keys() throws ConfigurateException {
        Set<String> keys = new TreeSet<>();
        collect("", node(), keys);
        keys.remove("prefix");
        return keys;
    }

    private static void collect(@NotNull String path, @NotNull ConfigurationNode node, @NotNull Set<String> keys) {
        if (!node.isMap()) {
            keys.add(path);
            return;
        }
        node.childrenMap().forEach((key, child) -> collect(path.isEmpty() ? key.toString() : path + "." + key, child, keys));
    }

    public static @NotNull String text(@NotNull Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
