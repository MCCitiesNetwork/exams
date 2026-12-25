package com.minecraftcitiesnetwork.exams.paper.config;

import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageLoading;
import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFilesTest {

    @TempDir
    Path folder;

    private final List<String> warnings = new ArrayList<>();

    private ConfigFiles files() {
        return new ConfigFiles(this.folder, name -> ConfigFilesTest.class.getResourceAsStream("/" + name),
                this.warnings::add);
    }

    @Test
    void theBundledConfigGivesTheDefaultSettings() throws IOException {
        ExamsSettings settings = files().load().settings();
        Assertions.assertEquals(new ExamsSettings(5, 0, 60, "Exams"), settings);
        Assertions.assertEquals(List.of(), this.warnings);
    }

    @Test
    void theOperatorsFileIsWrittenOnceAndTheReferenceCopyEveryTime() throws IOException {
        files().load();
        Path live = this.folder.resolve("config.yml");
        Path reference = this.folder.resolve("defaults").resolve("config.yml");
        Files.writeString(live, "block-max-distance: 9\ndisconnect-grace-seconds: 30\n"
                + "bedrock-button-max-length: 40\ntreasury-account: Fees\n");
        Files.writeString(reference, "stale");
        ExamsSettings settings = files().load().settings();
        Assertions.assertEquals(new ExamsSettings(9, 30, 40, "Fees"), settings);
        Assertions.assertTrue(Files.readString(live).contains("block-max-distance: 9"));
        try (InputStream bundled = ConfigFilesTest.class.getResourceAsStream("/config.yml")) {
            Assertions.assertNotNull(bundled);
            Assertions.assertEquals(new String(bundled.readAllBytes(), StandardCharsets.UTF_8), Files.readString(reference));
        }
    }

    @Test
    void theGraceTimeOf1xIsKeptUntilTheNewSettingIsWritten() throws IOException {
        Path live = this.folder.resolve("config.yml");
        String old = "block-max-distance: 5\nbedrock-button-max-length: 60\ntreasury-account: Exams\n"
                + "plugin:\n  delay-exam-cancellation-on-disconnect: ";
        Files.writeString(live, old + "true\n");
        Assertions.assertEquals(300, files().load().settings().disconnectGraceSeconds());
        Assertions.assertEquals(1, this.warnings.size(), this.warnings.toString());
        Assertions.assertTrue(this.warnings.getFirst().contains("delay-exam-cancellation-on-disconnect")
                && this.warnings.getFirst().contains("disconnect-grace-seconds: 300"), this.warnings.getFirst());

        Files.writeString(live, old + "false\n");
        Assertions.assertEquals(0, files().load().settings().disconnectGraceSeconds());

        Files.writeString(live, old + "true\ndisconnect-grace-seconds: 0\n");
        Assertions.assertEquals(0, files().load().settings().disconnectGraceSeconds());
    }

    @Test
    void aMissingSettingWarnsAndFallsBackToItsDefault() throws IOException {
        Files.writeString(this.folder.resolve("config.yml"), "treasury-account: Fees\n");
        ExamsSettings settings = files().load().settings();
        Assertions.assertEquals(5, settings.blockMaxDistance());
        Assertions.assertEquals(60, settings.bedrockButtonMaxLength());
        Assertions.assertEquals(1, this.warnings.size());
        Assertions.assertTrue(this.warnings.getFirst().contains("block-max-distance"), this.warnings.getFirst());
    }

    @Test
    void aSettingOutOfRangeFailsTheLoadNamingTheFileAndTheSetting() throws IOException {
        Files.writeString(this.folder.resolve("config.yml"), "block-max-distance: 0\ntreasury-account: Fees\n");
        IOException failure = Assertions.assertThrows(IOException.class, () -> files().load());
        Assertions.assertTrue(failure.getMessage().contains("config.yml"), failure.getMessage());
        Assertions.assertTrue(failure.getMessage().contains("block-max-distance"), failure.getMessage());
    }

    @Test
    void aBrokenFileFailsTheLoadNamingTheFile() throws IOException {
        Files.writeString(this.folder.resolve("config.yml"), "block-max-distance: [unclosed\n");
        IOException failure = Assertions.assertThrows(IOException.class, () -> files().load());
        Assertions.assertTrue(failure.getMessage().contains("config.yml"), failure.getMessage());
    }

    @Test
    void theOperatorsWordingWinsAndMessagesTheyLackComeFromTheJar() throws IOException {
        Files.writeString(this.folder.resolve("messages.yml"), "answer:\n  not-taking-exam: 'Nope'\n");
        var messages = files().load().messages();
        Assertions.assertEquals("Nope", messages.node("answer", "not-taking-exam").getString());
        Assertions.assertFalse(messages.node("cancel", "cancelled").virtual());
    }

    @Test
    void aMessageSetToNothingStaysEmpty() throws IOException {
        Files.writeString(this.folder.resolve("messages.yml"), "prefix: ''\nbedrock:\n  footer: ''\n");
        var messages = files().load().messages();
        Assertions.assertEquals("", messages.node("prefix").getString());
        Assertions.assertEquals("", messages.node("bedrock", "footer").getString());
        Assertions.assertFalse(messages.node("bedrock", "prompt").virtual());

        MessageContainer loaded = new MessageContainer();
        MessageLoading.load(loaded, messages);
        Assertions.assertEquals("", TestMessages.text(loaded.messageFor(MessageKeys.BEDROCK_FOOTER)));
        Assertions.assertEquals("Only players can do that.",
                TestMessages.text(loaded.messageFor(MessageKeys.COMMON_PLAYERS_ONLY)).strip());
    }

    @Test
    void aMessageKeyWithNoValueGetsTheBundledText() throws IOException {
        Files.writeString(this.folder.resolve("messages.yml"), "prefix:\nbedrock:\n");
        var messages = files().load().messages();
        Assertions.assertNotNull(messages.node("prefix").getString());
        Assertions.assertNotNull(messages.node("bedrock", "footer").getString());
    }
}
