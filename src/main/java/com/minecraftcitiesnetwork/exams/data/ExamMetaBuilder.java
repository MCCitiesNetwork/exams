package com.minecraftcitiesnetwork.exams.data;

import com.minecraftcitiesnetwork.exams.data.predicate.ExamPredicate;
import org.bukkit.OfflinePlayer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ExamMetaBuilder {

    private String name;
    private List<String> need;
    private Set<ExamPredicate> examPredicates;
    private double cost;
    private double minPassScore;

    private boolean refundOnCancel;

    private OfflinePlayer administrator;

    ExamMetaBuilder() {
    }

    public ExamMetaBuilder name(String name) {
        this.name = name;
        return this;
    }

    public ExamMetaBuilder need(List<String> need) {
        this.need = need;
        return this;
    }

    public ExamMetaBuilder cost(double cost) {
        this.cost = cost;
        return this;
    }

    public ExamMetaBuilder minPassScore(double passRate) {
        this.minPassScore = passRate;
        return this;
    }

    public ExamMetaBuilder examPredicates(Set<ExamPredicate> predicates) {
        this.examPredicates = new HashSet<>(predicates);
        return this;
    }

    public ExamMetaBuilder refundedOnCancel(boolean refundOnCancel) {
        this.refundOnCancel = refundOnCancel;
        return this;
    }

    public ExamMetaBuilder administrator(OfflinePlayer administrator) {
        this.administrator = administrator;
        return this;
    }

    public ExamMeta build() {
        return new ExamMeta(name, need, examPredicates, cost, minPassScore, refundOnCancel, administrator);
    }

}
