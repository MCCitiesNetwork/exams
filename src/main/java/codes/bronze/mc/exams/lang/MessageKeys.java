package codes.bronze.mc.exams.lang;

import co.aikar.locales.MessageKey;
import co.aikar.locales.MessageKeyProvider;

public enum MessageKeys implements MessageKeyProvider {

    ERROR__ANSWER__NOT_TAKING_EXAM,
    ERROR__ANSWER__INVALID_CHARACTER,
    ERROR__ANSWER__INVALID_LETTER,
    ERROR__ANSWER__INVALID_QUESTION,


    ERROR__CREATE__EXAM_NOT_FOUND,
    ERROR__CREATE__NOT_LOOKING_AT_A_SIGN,
    ERROR__CREATE__FAIL,


    ERROR__RELOAD__FAIL,

    ERROR__SIGN__NOT_ENOUGH_MONEY,
    ERROR__SIGN__MISSING_NEEDED_EXAMS,
    ERROR__SIGN__ALREADY_TAKING_EXAM,
    ERROR__SIGN__NO_SIGN_FOUND,


    MESSAGE__CREATE__SUCCESSFUL,
    MESSAGE__RELOAD__SUCCESSFUL,

    MESSAGE__EXAM__SCORE,
    MESSAGE__EXAM__FAIL,
    MESSAGE__EXAM__PASS,
    MESSAGE__EXAM__CANCELLED,
    MESSAGE__EXAM__CANCEL_REFUNDED,
    MESSAGE__EXAM__CANCEL_NOT_REFUNDED;


    private final MessageKey messageKey = MessageKey.of(name().toLowerCase().replace("__", ".").replace("_", "-"));


    @Override
    public MessageKey getMessageKey() {
        return messageKey;
    }

}
