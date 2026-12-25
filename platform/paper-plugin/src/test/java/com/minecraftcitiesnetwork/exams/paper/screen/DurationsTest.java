package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import java.time.Duration;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DurationsTest {

    private static String format(Duration duration) {
        return TestMessages.text(Durations.format(TestMessages.shipped(), duration));
    }

    @Test
    void eachMagnitudeUsesItsOwnMessage() {
        Assertions.assertEquals("45s", format(Duration.ofSeconds(45)));
        Assertions.assertEquals("1m 0s", format(Duration.ofSeconds(60)));
        Assertions.assertEquals("2h 5m", format(Duration.ofMinutes(125)));
        Assertions.assertEquals("1d 0h 1m", format(Duration.ofDays(1).plusMinutes(1)));
    }

    @Test
    void partSecondsRoundUpSoAWaitNeverReadsAsZero() {
        Assertions.assertEquals("1s", format(Duration.ofMillis(10)));
        Assertions.assertEquals("0s", format(Duration.ZERO));
    }
}
