package com.minecraftcitiesnetwork.exams.paper;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class FailedWritesTest {

    private final List<String> written = new ArrayList<>();
    private final List<Runnable> retries = new ArrayList<>();
    private final FailedWrites<String> writes = new FailedWrites<>(row -> {
        if (row.equals("bad")) {
            throw new IllegalStateException("refused");
        }
        this.written.add(row);
    }, this.retries::add);

    @Test
    void oneThatNeverWorksDoesNotHoldUpTheRest() {
        this.writes.add("bad");
        this.writes.add("a");
        this.writes.add("b");
        Assertions.assertEquals(1, this.retries.size(), "one timer for them all");
        this.retries.removeFirst().run();
        Assertions.assertEquals(List.of(), this.written);
        this.retries.removeFirst().run();
        Assertions.assertEquals(List.of("a", "b"), this.written);
        Assertions.assertEquals(List.of("bad"), this.writes.left());
    }
}
