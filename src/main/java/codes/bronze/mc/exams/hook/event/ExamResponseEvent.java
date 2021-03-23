package codes.bronze.mc.exams.hook.event;

import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.Question;
import codes.bronze.mc.exams.hook.event.base.ExamEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public final class ExamResponseEvent extends ExamEvent implements Cancellable {

    private final Question question;
    private final String response;
    private final boolean right;
    private boolean cancelled;


    @Contract(pure = true)
    public ExamResponseEvent(@NotNull final Exam exam, @NotNull final Player player) {
        super(exam, player);

        this.question = exam.getQuestion().orElse(null);
        this.response = exam.getResponse().orElse(null);

        this.right = getExam().getData().getResponseForQuestionAt(getExam().getQuestionIndex())
            .map(response -> response.equals(getExam().getResponses().get(getExam().getQuestionIndex()))).orElse(false);
    }


    @NotNull
    @Contract(pure = true)
    public Optional<Question> getQuestion() {
        return Optional.ofNullable(this.question);
    }

    @Contract(pure = true)
    public Optional<String> getResponse() {
        return Optional.ofNullable(this.response);
    }


    @Contract(pure = true)
    public boolean wasRight() {
        return this.right;
    }

    @Contract(pure = true)
    public boolean wasWrong() {
        return !wasRight();
    }


    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(final boolean cancel) {
        this.cancelled = cancel;
    }

}
