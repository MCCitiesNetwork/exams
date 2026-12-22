package com.minecraftcitiesnetwork.exams.paper.exam;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CommandTextTest {

    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @Test
    void thePlayerIsFilledInWithoutPlaceholderApi() {
        Assertions.assertEquals("lp user Steve parent add driver 00000000-0000-4000-8000-000000000001",
                CommandText.fill("lp user %player_name% parent add driver %player_uuid%", "Steve", ID, UnaryOperator.identity()));
    }

    @Test
    void placeholderApiRunsFirst() {
        Assertions.assertEquals("pay Steve 10",
                CommandText.fill("pay %player_name% %bonus%", "Steve", ID, text -> text.replace("%bonus%", "10")));
    }

    @Test
    void aLeadingSlashIsDropped() {
        Assertions.assertEquals("say hi", CommandText.fill("/say hi", "Steve", ID, UnaryOperator.identity()));
    }

    @Test
    void aCommandWhosePlaceholderThrowsIsLoggedAndTheRestStillRun() {
        List<String> ran = new ArrayList<>();
        List<LogRecord> logs = new ArrayList<>();
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.setFilter(record -> {
            logs.add(record);
            return false;
        });
        CommandText.runAll(List.of("say %broken%", "say %missing%", "fail", "unknown", "say done"), line -> {
            if (line.contains("%broken%")) {
                throw new IllegalStateException("the expansion broke");
            }
            if (line.contains("%missing%")) {
                throw new NoClassDefFoundError("the expansion was built for another version");
            }
            return line;
        }, line -> {
            if (line.equals("fail")) {
                throw new IllegalStateException("the command broke");
            }
            ran.add(line);
            return !line.equals("unknown");
        }, logger);
        Assertions.assertEquals(List.of("unknown", "say done"), ran);
        Assertions.assertEquals(List.of(Level.SEVERE, Level.SEVERE, Level.SEVERE, Level.WARNING),
                logs.stream().map(LogRecord::getLevel).toList());
        Assertions.assertTrue(logs.getFirst().getMessage().contains("say %broken%"), logs.getFirst().getMessage());
    }
}
