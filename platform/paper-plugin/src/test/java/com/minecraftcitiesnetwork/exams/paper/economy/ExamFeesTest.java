package com.minecraftcitiesnetwork.exams.paper.economy;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ExamFeesTest {

    @Test
    void feesRoundHalfUpToCents() {
        Assertions.assertEquals(12.35, ExamFees.payable(12.345));
        Assertions.assertEquals(12.34, ExamFees.payable(12.3449));
        Assertions.assertEquals(50.0, ExamFees.payable(50));
    }

    @Test
    void aFeeUnderHalfACentIsFree() {
        Assertions.assertEquals(0.0, ExamFees.payable(0.004));
        Assertions.assertFalse(ExamFees.due(0.004));
        Assertions.assertTrue(ExamFees.due(0.005));
    }
}
