package com.minecraftcitiesnetwork.exams.data;

import java.util.List;
import java.util.Objects;

public final class ExamDataBuilder {

    private String name;
    private ExamMeta metadata;
    private List<String> passCmds;
    private List<String> takeCmds;
    private List<Integer> responses;
    private List<Question> questions;

    ExamDataBuilder() {
    }

    public ExamDataBuilder name(String name) {
        this.name = name;
        return this;
    }

    public ExamDataBuilder metadata(ExamMeta metadata) {
        this.metadata = metadata;
        return this;
    }

    public ExamDataBuilder passCmds(List<String> passCmds) {
        this.passCmds = passCmds;
        return this;
    }

    public ExamDataBuilder takeCmds(List<String> takeCmds) {
        this.takeCmds = takeCmds;
        return this;
    }

    public ExamDataBuilder responses(List<Integer> responses) {
        this.responses = responses;
        return this;
    }

    public ExamDataBuilder questions(List<Question> questions) {
        this.questions = questions;
        return this;
    }

    public ExamData build() {
        Objects.requireNonNull(name, "name cannot be null!");
        Objects.requireNonNull(metadata, "metadata cannot be null!");
        Objects.requireNonNull(passCmds, "pass commands cannot be null!");
        Objects.requireNonNull(takeCmds, "take commands cannot be null!");
        Objects.requireNonNull(responses, "responses cannot be null!");
        Objects.requireNonNull(questions, "questions cannot be null!");
        return new ExamData(name, metadata, passCmds, takeCmds, responses, questions);
    }

}
