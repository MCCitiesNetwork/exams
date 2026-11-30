package com.minecraftcitiesnetwork.exams.data;

import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DialogClickKeysTest {

    @Test
    void answerKeyRoundTripsTheQuestionAndAnswerIndex() {
        final Key key = DialogClickKeys.answer(12, 3);

        assertEquals(Optional.of(new DialogClickKeys.AnswerClick(12, 3)), DialogClickKeys.parseAnswer(key));
    }

    @Test
    void firstQuestionAndFirstAnswerRoundTrip() {
        final Key key = DialogClickKeys.answer(0, 0);

        assertEquals(Optional.of(new DialogClickKeys.AnswerClick(0, 0)), DialogClickKeys.parseAnswer(key));
    }

    @Test
    void keyFromAnotherPluginIsNotAnAnswer() {
        assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("other", "answer/1/2")));
    }

    @Test
    void malformedAnswerKeysAreRejected() {
        assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("exams", "save_exit")));
        assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("exams", "answer/1")));
        assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("exams", "answer/1/2/3")));
        assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("exams", "answer/a/2")));
        assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("exams", "answer/-1/2")));
        assertEquals(Optional.empty(), DialogClickKeys.parseAnswer(Key.key("exams", "answer/1/99999999999")));
    }
}
