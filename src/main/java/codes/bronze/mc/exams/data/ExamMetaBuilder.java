package codes.bronze.mc.exams.data;

import java.util.List;

public final class ExamMetaBuilder {

    private String name;
    private List<String> need;
    private double cost;
    private double minPassScore;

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

    public ExamMeta build() {
        return new ExamMeta(name, need, cost, minPassScore);
    }

}
