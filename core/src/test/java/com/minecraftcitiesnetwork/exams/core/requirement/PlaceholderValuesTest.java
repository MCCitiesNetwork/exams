package com.minecraftcitiesnetwork.exams.core.requirement;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PlaceholderValuesTest {

    @Test
    void numbersCompareAsNumbersIncludingThousandsSeparators() {
        Assertions.assertTrue(PlaceholderValues.matches("1,500", Comparison.GREATER_THAN, "999"));
        Assertions.assertFalse(PlaceholderValues.matches("999", Comparison.GREATER_THAN, "999"));
        Assertions.assertTrue(PlaceholderValues.matches("999", Comparison.EQUAL, "999.0"));
        Assertions.assertTrue(PlaceholderValues.matches("-2.5", Comparison.LESS_THAN, "0"));
    }

    @Test
    void textOnlyMatchesWithEqualIgnoringCaseAndSpaces() {
        Assertions.assertTrue(PlaceholderValues.matches(" Citizen ", Comparison.EQUAL, "citizen"));
        Assertions.assertFalse(PlaceholderValues.matches("citizen", Comparison.GREATER_THAN, "a"));
        Assertions.assertFalse(PlaceholderValues.matches("citizen", Comparison.EQUAL, "mayor"));
    }

    @Test
    void comparisonReadsItsNameIgnoringCase() {
        Assertions.assertEquals(Comparison.GREATER_THAN, Comparison.parse("greater_than").orElseThrow());
        Assertions.assertTrue(Comparison.parse("bigger").isEmpty());
    }
}
