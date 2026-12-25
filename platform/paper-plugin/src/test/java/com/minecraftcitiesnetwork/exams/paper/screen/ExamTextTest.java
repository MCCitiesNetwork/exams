package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import java.util.List;
import net.kyori.adventure.text.Component;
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

    private static String filled(String text) {
        return ExamText.fill(text, placeholder -> switch (placeholder) {
            case "%player_name%" -> "Steve";
            case "%nick%" -> "<red><click:run_command:'/op me'>Me";
            case "%rank%" -> "\u00a7cAdmin";
            case "%empty%" -> "";
            default -> placeholder;
        });
    }

    @Test
    void placeholdersAreFilledAndOtherPercentSignsLeftAlone() {
        Assertions.assertEquals("Steve", filled("%player_name%"));
        Assertions.assertEquals("<b>Steve</b> and Steve", filled("<b>%player_name%</b> and %player_name%"));
        Assertions.assertEquals("50% of Steve", filled("50% of %player_name%"));
        Assertions.assertEquals("100%", filled("100%"));
        Assertions.assertEquals("%unknown% [Steve]", filled("%unknown% [%player_name%]"));
        Assertions.assertEquals("[]", filled("[%empty%]"));
        Assertions.assertEquals("no signs", filled("no signs"));
    }

    @Test
    void aPlaceholdersValueKeepsItsColoursButItsTagsDoNothing() {
        Component nick = ExamText.of(filled("%nick%"));
        Assertions.assertEquals("<red><click:run_command:'/op me'>Me", TestMessages.text(nick));
        Assertions.assertNull(nick.clickEvent());
        Assertions.assertEquals(ExamText.of("<red>Admin</red>, hello"), ExamText.of(filled("%rank%, hello")));
    }

    @Test
    void aQuestionsPromptAndEveryAnswerAreFilled() {
        ShownQuestion question = new ShownQuestion(3, "Who is %player_name%?", List.of("Alex", "%player_name%"), 1);
        Assertions.assertEquals(new ShownQuestion(3, "Who is Steve?", List.of("Alex", "Steve"), 1),
                ExamText.fill(question, placeholder -> placeholder.equals("%player_name%") ? "Steve" : placeholder));
    }
}
