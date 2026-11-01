package com.minecraftcitiesnetwork.exams.data;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ExamData(@Contract(pure = true) @NotNull String name, @Contract(pure = true) @NotNull ExamMeta metadata,
                       @NotNull List<String> passCmds, @NotNull List<String> takeCmds, @NotNull List<Integer> responses,
                       @NotNull List<Question> questions) {

    @NotNull
    public static final ExamData EMPTY = new ExamData(
            "None",
            ExamMeta.EMPTY,
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList()
    );

    public static @NotNull ExamDataBuilder builder() {
        return new ExamDataBuilder();
    }

    @Override
    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<String> passCmds() {
        return Collections.unmodifiableList(this.passCmds);
    }

    @Override
    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<String> takeCmds() {
        return Collections.unmodifiableList(this.takeCmds);
    }

    @Override
    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<Integer> responses() {
        return Collections.unmodifiableList(this.responses);
    }

    @Override
    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<Question> questions() {
        return Collections.unmodifiableList(this.questions);
    }


    @NotNull
    public Optional<Question> getQuestionAt(final int index) {
        return Optional.of(index).filter(it -> it >= 0 && it < this.questions.size()).map(this.questions::get);
    }

    @NotNull
    public Optional<Integer> getResponseForQuestionAt(final int index) {
        return Optional.of(index).filter(it -> it >= 0 && it < this.responses.size()).map(this.responses::get);
    }


    public double calculateScore(final int[] responses) {
        if (this.responses.isEmpty()) {
            return 0.0;
        }
        int correct = 0;
        final int[] correctResponses = this.responses.stream().mapToInt(Integer::intValue).toArray();

        if (correctResponses.length <= responses.length) {
            for (int i = 0; i < correctResponses.length; i++) {
                int correctResponse = correctResponses[i];
                int actual = responses[i];
                if (correctResponse == actual) {
                    correct++;
                }
            }
        } else {
            for (int i = 0; i < responses.length; i++) {
                int correctResponse = correctResponses[i];
                int actual = responses[i];
                if (correctResponse == actual) {
                    correct++;
                }
            }
        }
        return (double) correct / correctResponses.length;
    }

    public double calculateScorePercentage(int[] responses) {
        return calculateScore(responses) * 100;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.name, this.metadata, this.responses, this.questions);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ExamData that)) {
            return false;
        }

        return this.name.equals(that.name) && this.metadata.equals(that.metadata) && this.responses.equals(that.responses) && this.questions
                .equals(that.questions);
    }

    @Override
    public String toString() {
        return String
                .format(
                        "ExamData[name: %s, metadata: %s, responses: %s, questions: %s]",
                        this.name,
                        this.metadata,
                        this.responses,
                        this.questions
                );
    }

}
