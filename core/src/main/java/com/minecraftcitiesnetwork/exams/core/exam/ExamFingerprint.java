package com.minecraftcitiesnetwork.exams.core.exam;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.jetbrains.annotations.NotNull;

/**
 * What a saved attempt's draw depends on: the pass mark and each question's prompt, answers and
 * right answer. Two exams with the same fingerprint read a draw the same way. The name, fee, pool
 * size, shuffling, rewards and commands are left out: changing them does not change the questions
 * a player was answering.
 */
public final class ExamFingerprint {

    private ExamFingerprint() {
    }

    public static @NotNull String of(@NotNull ExamDefinition exam) {
        MessageDigest digest = sha256();
        update(digest, Double.toString(exam.passPercentage()));
        update(digest, Integer.toString(exam.questions().size()));
        for (Question question : exam.questions()) {
            update(digest, question.prompt());
            update(digest, Integer.toString(question.correct()));
            update(digest, Integer.toString(question.answers().size()));
            question.answers().forEach(answer -> update(digest, answer));
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /** Each value with its length first, so "ab"+"c" and "a"+"bc" do not collide. */
    private static void update(@NotNull MessageDigest digest, @NotNull String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(Integer.toString(bytes.length).getBytes(StandardCharsets.US_ASCII));
        digest.update((byte) ':');
        digest.update(bytes);
    }

    private static @NotNull MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Every Java runtime has SHA-256", ex);
        }
    }
}
