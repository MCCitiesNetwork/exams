package com.minecraftcitiesnetwork.exams.paper.screen;

import com.minecraftcitiesnetwork.exams.core.exam.Attempt;
import com.minecraftcitiesnetwork.exams.core.exam.ShownQuestion;
import com.minecraftcitiesnetwork.exams.paper.config.ExamsSettings;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Shows an attempt's current question: a Bedrock form to Bedrock players when Floodgate is
 * installed, a dialog to everyone else. What they show is built and tested in
 * {@link BedrockQuestionForm} and {@link DialogContent}; this class only needs a live server.
 */
public final class QuestionScreens {

    private static final int BUTTON_WIDTH = 120;
    private static final int COLUMNS = 2;

    private final MessageContainer messages;
    private final Supplier<ExamsSettings> settings;
    private final BedrockForms bedrock;

    public QuestionScreens(@NotNull MessageContainer messages, @NotNull Supplier<ExamsSettings> settings,
                           @NotNull BedrockForms bedrock) {
        this.messages = messages;
        this.settings = settings;
        this.bedrock = bedrock;
    }

    /**
     * Does nothing when the attempt has no question left.
     *
     * @param placeholders fills one {@code %...%} for the player, as {@link ExamText#fill} asks
     */
    public void show(@NotNull Player player, @NotNull Attempt attempt, @NotNull Instant now, @NotNull AnswerHandler onAnswer,
                     @NotNull UnaryOperator<String> placeholders) {
        Optional<ShownQuestion> current = attempt.currentQuestion();
        if (current.isEmpty()) {
            return;
        }
        ShownQuestion question = ExamText.fill(current.get(), placeholders);
        Component examName = ExamText.of(ExamText.fill(attempt.examName(), placeholders));
        if (this.bedrock.isBedrockPlayer(player)) {
            BedrockQuestionForm form = BedrockQuestionForm.build(this.messages, this.settings.get().bedrockButtonMaxLength(),
                    examName, question, attempt.questionCount());
            // The form may be answered long after it is sent: keep the id, not the Player.
            UUID playerId = player.getUniqueId();
            this.bedrock.send(player, form, answer -> onAnswer.answer(playerId, question.index(), answer));
            return;
        }
        player.showDialog(dialog(DialogContent.build(this.messages, examName, question, attempt.questionCount(),
                attempt.timeLeft(now))));
    }

    /** Closes the question the player has open, if any. */
    public void close(@NotNull Player player) {
        if (this.bedrock.isBedrockPlayer(player)) {
            this.bedrock.close(player);
        } else {
            player.closeDialog();
        }
    }

    private static @NotNull Dialog dialog(@NotNull DialogContent content) {
        List<ActionButton> answers = content.answers().stream()
                .map(answer -> ActionButton.create(answer.label(), content.answerTooltip(), BUTTON_WIDTH,
                        DialogAction.customClick(answer.key(), null)))
                .toList();
        // A button with no action only closes the dialog, which is all Save & Exit does.
        ActionButton saveExit = ActionButton.create(content.saveExit(), content.saveExitTooltip(), BUTTON_WIDTH, null);
        DialogBase base = DialogBase.builder(content.title())
                .body(List.of(DialogBody.plainMessage(content.body())))
                .canCloseWithEscape(true)
                .build();
        return Dialog.create(builder -> builder.empty().base(base).type(DialogType.multiAction(answers, saveExit, COLUMNS)));
    }
}
