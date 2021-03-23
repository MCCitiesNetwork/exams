package codes.bronze.mc.exams.data;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class Question {

    @NotNull
    public static final Question NONE = new Question("", Collections.emptyList());


    @NotNull
    private final String question;
    @NotNull
    private final List<String> response;


    @Contract(pure = true)
    private Question(@NotNull final String question, @NotNull final List<String> response) {
        this.question = question;
        this.response = response;
    }

    @NotNull
    @Contract("_, _ -> new")
    public static Question of(@NotNull final String question, @NotNull final Collection<String> response) {
        return new Question(question, new ArrayList<>(response));
    }

    @NotNull
    @Contract(pure = true)
    public String getQuestion() {
        return this.question;
    }

    @NotNull
    @Contract(pure = true)
    @Unmodifiable
    public List<String> getResponse() {
        return Collections.unmodifiableList(this.response);
    }

    @NotNull
    public Optional<String> getResponseAt(final int index) {
        return Optional.of(index).filter(it -> it >= 0 && it < this.response.size()).map(this.response::get);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Question)) {
            return false;
        }

        final Question that = (Question) o;
        return this.question.equals(that.question) && this.response.equals(that.response);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.question, this.response);
    }

    @Override
    public String toString() {
        return String.format("Question['%s', response: %s]", this.question, this.response);
    }

}
