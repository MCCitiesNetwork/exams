package com.minecraftcitiesnetwork.exams.paper.exam;

import java.util.UUID;
import java.util.function.UnaryOperator;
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
}
