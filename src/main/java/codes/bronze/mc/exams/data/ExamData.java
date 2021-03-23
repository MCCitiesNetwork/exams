package codes.bronze.mc.exams.data;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ExamData {

    @NotNull
    public static final ExamData NONE =
        new ExamData("None", ExamMeta.NONE, Collections.emptyList(), Collections.emptyList(), Collections.emptyList());


    @NotNull
    private final String name;
    @NotNull
    private final ExamMeta metadata;
    @NotNull
    private final List<String> passCmds;
    @NotNull
    private final List<Integer> responses;
    @NotNull
    private final List<Question> questions;


    @Contract(pure = true)
    public ExamData(@NotNull final String name, @NotNull final ExamMeta metadata, @NotNull final List<String> passCmds,
        @NotNull final List<Integer> responses, @NotNull final List<Question> questions) {
        this.name = name;

        this.metadata = metadata;
        this.passCmds = passCmds;

        this.responses = responses;
        this.questions = questions;
    }


    @NotNull
    @Contract(pure = true)
    public String getName() {
        return name;
    }


    @NotNull
    @Contract(pure = true)
    public ExamMeta getMetadata() {
        return metadata;
    }

    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<String> getPassCmds() {
        return Collections.unmodifiableList(this.passCmds);
    }


    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<Integer> getResponses() {
        return Collections.unmodifiableList(this.responses);
    }

    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<Question> getQuestions() {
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


    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ExamData)) {
            return false;
        }

        final ExamData that = (ExamData) o;
        return this.name.equals(that.name) && this.metadata.equals(that.metadata) && this.responses.equals(that.responses) && this.questions
            .equals(that.questions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.name, this.metadata, this.responses, this.questions);
    }

    @Override
    public String toString() {
        return String
            .format("ExamData[name: %s, metadata: %s, responses: %s, questions: %s]", this.name, this.metadata, this.responses, this.questions);
    }

}
