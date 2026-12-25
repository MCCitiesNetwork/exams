package com.minecraftcitiesnetwork.exams.core.exam;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class AnswerLettersTest {

    @Test
    void lettersRunFromAForTheFirstAnswerToZForTheTwentySixth() {
        Assertions.assertEquals('A', AnswerLetters.letter(0));
        Assertions.assertEquals('Z', AnswerLetters.letter(25));
        Assertions.assertThrows(IllegalArgumentException.class, () -> AnswerLetters.letter(26));
        Assertions.assertThrows(IllegalArgumentException.class, () -> AnswerLetters.letter(-1));
    }

    @Test
    void aLetterReadsBackToItsIndexIgnoringCase() {
        Assertions.assertEquals(0, AnswerLetters.index('a').orElseThrow());
        Assertions.assertEquals(25, AnswerLetters.index('Z').orElseThrow());
        Assertions.assertTrue(AnswerLetters.index('1').isEmpty());
        Assertions.assertTrue(AnswerLetters.index('[').isEmpty());
    }
}
