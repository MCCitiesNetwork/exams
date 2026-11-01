package com.minecraftcitiesnetwork.exams.data;

import com.minecraftcitiesnetwork.exams.ExamDialogHandler;
import com.minecraftcitiesnetwork.exams.ExamsPlugin;
import com.minecraftcitiesnetwork.exams.yaml.YamlReaderFormData;
import com.google.common.primitives.Ints;
import com.google.inject.Inject;
import com.google.inject.assistedinject.Assisted;
import org.bukkit.Server;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class Exam {

    @NotNull
    private final ExamData data;

    @NotNull
    private final UUID playerId;

    @NotNull
    private final Server server;

    private final int[] responses;

    @Inject
    private ExamsPlugin plugin;
    @Inject
    private YamlReaderFormData formDataReader;
    @Inject
    private ExamDialogHandler examDialogHandler;

    private int questionIndex = 0;


    @Inject
    @Contract(pure = true)
    Exam(@NotNull Server server, @Assisted @NotNull final ExamData data, @Assisted @NotNull final UUID player) {
        this.server = server;
        this.data = data;
        this.playerId = player;

        this.responses = new int[data.questions().size()];
        Arrays.fill(this.responses, -1);
    }


    @NotNull
    @Contract(pure = true)
    public ExamData getData() {
        return this.data;
    }

    @NotNull
    @Contract(pure = true)
    public Optional<Player> getPlayer() {
        return Optional.ofNullable(this.server.getPlayer(this.playerId));
    }


    @Contract(pure = true)
    public int getQuestionIndex() {
        return this.questionIndex;
    }


    @NotNull
    public Optional<Question> getQuestion() {
        return this.data.getQuestionAt(this.questionIndex);
    }

    @NotNull
    public Optional<String> getResponse() {
        return getQuestion()
                .flatMap(question -> Optional
                        .of(this.responses[this.questionIndex])
                        .filter(i -> i != -1)
                        .flatMap(question::getResponseAt));
    }


    @NotNull
    @Contract(pure = true)
    @UnmodifiableView
    public List<Integer> getResponses() {
        return Collections.unmodifiableList(Ints.asList(responses));
    }


    public boolean promptQuestion() {
        final Optional<Player> player = getPlayer();
        final Optional<Question> question = getQuestion();
        if (question.isEmpty() || player.isEmpty()) {
            return false;
        }
        final ConfigurationSection section = plugin.getConfig().getConfigurationSection("forms");
        formDataReader.read(section).ifPresent(it -> {
            examDialogHandler.showQuestion(
                    player.get(),
                    it,
                    question.get(),
                    questionIndex,
                    this.data.questions().size()
            );
        });
        return true;
    }

    public boolean acceptResponse(final int responseIndex) {
        if (!getQuestion().flatMap(question -> question.getResponseAt(responseIndex)).isPresent()) {
            return false;
        }

        this.responses[this.questionIndex++] = responseIndex;

        return true;
    }


    public boolean passing() {
        final ExamMeta meta = this.data.metadata();
        if (meta.getPassingScorePercentage() == 0) {
            return true;
        } else if (meta.getPassingScorePercentage() > 100.0 || meta.getPassingScorePercentage() == -1) {
            return false;
        }
        return this.data.calculateScorePercentage(this.responses) >= meta.getPassingScorePercentage();
    }

    public double calculateScore() {
        return this.data.calculateScore(this.responses);
    }

    public double calculateScorePercentage() {
        return calculateScore() * 100;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.data, this.playerId);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Exam)) {
            return false;
        }

        final Exam that = (Exam) o;
        return this.data.equals(that.data) && this.playerId.equals(that.playerId);
    }

}
