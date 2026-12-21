package com.minecraftcitiesnetwork.exams.api.event;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.event.HandlerList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ExamEventsTest {

    @Test
    void everyEventHasItsOwnHandlerList() {
        // A shared list would hand every exam event to a listener of any one of them.
        List<HandlerList> lists = List.of(
                ExamCommenceEvent.getHandlerList(),
                ExamConcludeEvent.getHandlerList(),
                ExamTriggerCreateEvent.getHandlerList(),
                ExamTriggerRemoveEvent.getHandlerList());
        Set<HandlerList> distinct = new HashSet<>(lists);
        Assertions.assertEquals(lists.size(), distinct.size());
    }
}
