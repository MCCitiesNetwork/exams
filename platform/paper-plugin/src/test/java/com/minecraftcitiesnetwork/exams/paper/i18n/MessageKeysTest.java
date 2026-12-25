package com.minecraftcitiesnetwork.exams.paper.i18n;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;

class MessageKeysTest {

    @Test
    void everyDeclaredKeyIsPresentInTheShippedFile() throws ConfigurateException, IllegalAccessException {
        Set<String> shipped = TestMessages.keys();
        for (String key : declaredKeys()) {
            Assertions.assertTrue(shipped.contains(key), "MessageKeys declares '" + key + "' but messages.yml has no such key");
        }
    }

    @Test
    void everyShippedKeyHasADeclaredConstant() throws ConfigurateException, IllegalAccessException {
        Set<String> declared = new HashSet<>(declaredKeys());
        for (String key : TestMessages.keys()) {
            Assertions.assertTrue(declared.contains(key), "messages.yml defines '" + key + "' but MessageKeys has no constant for it");
        }
    }

    private static List<String> declaredKeys() throws IllegalAccessException {
        List<String> keys = new ArrayList<>();
        for (Field field : MessageKeys.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
                keys.add((String) field.get(null));
            }
        }
        Assertions.assertTrue(keys.size() > 40, "reflection found " + keys.size() + " keys; the walk is broken");
        return keys;
    }
}
