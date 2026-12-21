package com.minecraftcitiesnetwork.exams.paper.command;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

class PermissionsTest {

    private static Set<String> constants() throws IllegalAccessException {
        Set<String> nodes = new TreeSet<>();
        for (Field field : ExamsPermissions.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
                nodes.add((String) field.get(null));
            }
        }
        return nodes;
    }

    private static ConfigurationNode declared() throws Exception {
        return YamlConfigurationLoader.builder().path(Path.of("src/main/resources/paper-plugin.yml")).build().load()
                .node("permissions");
    }

    @Test
    void everyCheckedNodeIsDeclaredWithADescriptionAndDefault() throws Exception {
        ConfigurationNode permissions = declared();
        for (String node : constants()) {
            ConfigurationNode entry = permissions.node(node);
            Assertions.assertFalse(entry.virtual(), node + " is not declared");
            Assertions.assertFalse(entry.node("description").getString("").isBlank(), node + " has no description");
            Assertions.assertTrue(Set.of("true", "op").contains(entry.node("default").getString("")), node + " has no default");
        }
    }

    @Test
    void everyDeclaredNodeIsChecked() throws Exception {
        Set<String> declared = new TreeSet<>();
        declared().childrenMap().keySet().forEach(key -> declared.add(key.toString()));
        Assertions.assertEquals(constants(), declared);
    }
}
