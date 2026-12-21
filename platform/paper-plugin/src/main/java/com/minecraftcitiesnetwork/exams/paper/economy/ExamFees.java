package com.minecraftcitiesnetwork.exams.paper.economy;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The one place a fee is rounded, so what is charged is what is shown. */
public final class ExamFees {

    private ExamFees() {
    }

    /** Economy providers reject or mangle more than 2 decimal places. */
    public static double payable(double fee) {
        return BigDecimal.valueOf(fee).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** Whether there is anything to charge once rounded. */
    public static boolean due(double fee) {
        return payable(fee) > 0;
    }
}
