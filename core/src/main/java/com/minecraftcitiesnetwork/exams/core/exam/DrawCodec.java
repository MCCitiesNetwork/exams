package com.minecraftcitiesnetwork.exams.core.exam;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** An attempt's draw as text, for the database: {@code 3:1,0,2;5:0,1}, one question after another. */
public final class DrawCodec {

    private DrawCodec() {
    }

    public static @NotNull String encode(@NotNull List<DrawnQuestion> draw) {
        return draw.stream()
                .map(question -> question.position() + ":" + question.order().stream().map(String::valueOf)
                        .collect(Collectors.joining(",")))
                .collect(Collectors.joining(";"));
    }

    /** @throws IllegalArgumentException for anything {@link #encode} would not have written */
    public static @NotNull List<DrawnQuestion> decode(@NotNull String text) {
        if (text.isEmpty()) {
            throw new IllegalArgumentException("an empty draw");
        }
        List<DrawnQuestion> draw = new ArrayList<>();
        // -1 keeps trailing empty parts, so "3:1;" is refused rather than read as one question.
        for (String part : text.split(";", -1)) {
            String[] halves = part.split(":", -1);
            if (halves.length != 2 || halves[1].isEmpty()) {
                throw new IllegalArgumentException("not a drawn question: " + part);
            }
            List<Integer> order = new ArrayList<>();
            for (String answer : halves[1].split(",", -1)) {
                order.add(index(answer));
            }
            draw.add(new DrawnQuestion(index(halves[0]), order));
        }
        return draw;
    }

    private static int index(@NotNull String text) {
        if (text.isEmpty() || !text.chars().allMatch(Character::isDigit)) {
            throw new IllegalArgumentException("not an index: " + text);
        }
        return Integer.parseInt(text);
    }
}
