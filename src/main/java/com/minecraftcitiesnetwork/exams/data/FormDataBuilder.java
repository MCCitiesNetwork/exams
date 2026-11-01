package com.minecraftcitiesnetwork.exams.data;

import com.google.inject.Inject;

public final class FormDataBuilder {

    @Inject
    private ExamFactory examFactory;

    private String prompt;
    private String choice;
    private String footer;

    public FormDataBuilder prompt(String prompt) {
        this.prompt = prompt;
        return this;
    }

    public FormDataBuilder choice(String choice) {
        this.choice = choice;
        return this;
    }

    public FormDataBuilder footer(String footer) {
        this.footer = footer;
        return this;
    }

    public FormData build() {
        return examFactory.createFormData(prompt, choice, footer);
    }

}
