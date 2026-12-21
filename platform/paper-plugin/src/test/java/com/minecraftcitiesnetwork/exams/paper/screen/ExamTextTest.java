package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ExamTextTest {

    @Test
    void commandSyntaxInAnAnswerStaysAsWritten() {
        Assertions.assertEquals("/realty subregion create <name> <parentRegion> <price>",
                TestMessages.text(ExamText.of("/realty subregion create <name> <parentRegion> <price>")));
    }

    @Test
    void operatorsMayFormatExamText() {
        var name = ExamText.of("<gold>Driving");
        Assertions.assertEquals("Driving", TestMessages.text(name));
        Assertions.assertEquals(NamedTextColor.GOLD, name.children().isEmpty() ? name.color() : name.children().getFirst().color());
    }

    @Test
    void brokenMarkupFallsBackToTheTextAsWritten() {
        Assertions.assertFalse(TestMessages.text(ExamText.of("<gold>Unclosed <click:run_command:")).isEmpty());
    }
}
