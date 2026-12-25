package com.minecraftcitiesnetwork.exams.paper.i18n;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.BasicConfigurationNode;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

class ChatTest {

    private final List<Component> received = new ArrayList<>();
    private final Audience player = new Audience() {
        @Override
        public void sendMessage(@NotNull Component message) {
            ChatTest.this.received.add(message);
        }
    };

    @Test
    void aMessageTurnedOffIsNotSent() throws SerializationException {
        Chat.send(this.player, message(""));

        Assertions.assertEquals(List.of(), this.received);
    }

    @Test
    void anyOtherMessageIsSentAsItIs() throws SerializationException {
        // A space is how an operator asks for an empty line.
        List<Component> messages = List.of(message("<red>No."), message("Yes."), message(" "));

        messages.forEach(message -> Chat.send(this.player, message));

        Assertions.assertEquals(messages, this.received);
    }

    private static @NotNull Component message(@NotNull String text) throws SerializationException {
        ConfigurationNode file = BasicConfigurationNode.root();
        file.node("common", "usage").set(text);
        MessageContainer messages = new MessageContainer();
        MessageLoading.load(messages, file);
        return messages.messageFor(MessageKeys.COMMON_USAGE);
    }
}
