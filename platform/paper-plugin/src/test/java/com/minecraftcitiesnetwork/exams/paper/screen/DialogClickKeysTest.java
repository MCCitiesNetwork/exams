package com.minecraftcitiesnetwork.exams.paper.screen;

import java.util.Optional;
import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DialogClickKeysTest {

    @Test
    void answerKeyRoundTripsTheQuestionAndAnswerIndex() {
        Assertions.assertEquals(Optional.of(new DialogClickKeys.AnswerClick(12, 3)),
                DialogClickKeys.parseAnswer(DialogClickKeys.answer(12, 3)));
    }

    @Test
    void firstQuestionAndFirstAnswerRoundTrip() {
        Assertions.assertEquals(Optional.of(new DialogClickKeys.AnswerClick(0, 0)),
                DialogClickKeys.parseAnswer(DialogClickKeys.answer(0, 0)));
    }

    @Test
    void keyFromAnotherPluginIsNotAnAnswer() {
        Assertions.assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("other", "answer/1/2")));
    }

    @Test
    void malformedAnswerKeysAreRejected() {
        for (String value : new String[] {"save_exit", "answer/1", "answer/1/2/3", "answer/a/2", "answer/-1/2",
                "answer/1/99999999999"}) {
            Assertions.assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("exams", value)), value);
        }
    }
}
