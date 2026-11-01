package com.minecraftcitiesnetwork.exams;

import com.minecraftcitiesnetwork.exams.data.Exam;
import com.minecraftcitiesnetwork.exams.data.FormData;
import com.minecraftcitiesnetwork.exams.data.Question;
import com.minecraftcitiesnetwork.exams.lang.MessageKeys;
import com.minecraftcitiesnetwork.exams.hook.Replacer;
import com.minecraftcitiesnetwork.exams.util.MessageBridge;
import com.minecraftcitiesnetwork.exams.util.State;
import com.google.inject.Inject;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Handles showing exam questions as Paper dialogs (1.21.7+) and processes
 * answer/exit button clicks via the Dialog API callbacks. Body shows the question
 * and possible answers; buttons select an answer or Save & Exit (close dialog;
 * use /exams show to reopen). Use /exams cancel to cancel the exam.
 */
public final class ExamDialogHandler implements State {

    private static final ClickCallback.Options ONE_USE = ClickCallback.Options.builder()
            .uses(1)
            .build();

    @Inject
    private Examiner examiner;
    @Inject
    private MessageBridge messageBridge;
    @Inject
    private Replacer replacer;

    @Override
    public void load() {
    }

    @Override
    public void kill() {
    }

    /**
     * Builds and shows a dialog for the current question: body text (prompt + answers only, no header/footer)
     * and buttons for each answer plus Save & Exit as the exit action below.
     */
    public void showQuestion(
            @NotNull final Player player,
            @NotNull final FormData formData,
            @NotNull final Question question,
            final int index,
            final int count
    ) {
        final Component bodyContent = formData.formatBodyForDialogMinimal(player, question);
        final List<ActionButton> actions = new ArrayList<>();

        final List<String> responses = question.getResponse();
        final Component answerTooltip = messageBridge.getComponent(player, MessageKeys.MESSAGE__EXAM__DIALOG_ANSWER_TOOLTIP);
        for (int i = 0; i < responses.size(); i++) {
            final int answerIndex = i;
            final char letter = (char) ('A' + i);
            final Component label = Component.text(String.valueOf(letter), NamedTextColor.YELLOW);
            actions.add(ActionButton.create(
                    label,
                    answerTooltip,
                    120,
                    DialogAction.customClick(
                            (view, audience) -> {
                                if (audience instanceof Player p) {
                                    handleAnswer(p, answerIndex);
                                }
                            },
                            ONE_USE
                    )
            ));
        }

        final Component saveExitLabel = messageBridge.getComponent(player, MessageKeys.MESSAGE__EXAM__DIALOG_SAVE_EXIT);
        final Component saveExitTooltip = messageBridge.getComponent(player, MessageKeys.MESSAGE__EXAM__DIALOG_SAVE_EXIT_TOOLTIP);
        final ActionButton saveExitButton =
                ActionButton.create(
                        saveExitLabel,
                        saveExitTooltip,
                        120,
                        DialogAction.customClick(
                                (view, audience) -> {
                                    if (audience instanceof Player p) {
                                        handleSaveExit(p);
                                    }
                                },
                                ONE_USE
                        )
                );

        // Build title from lang with {index}, {count}, and {name} placeholders
        final Optional<Exam> optionalExam = examiner.retrieveExam(player);
        final Component examNameComponent;
        if (optionalExam.isPresent()) {
            final String rawName = optionalExam.get().getData().metadata().getName();
            if (!rawName.isEmpty()) {
                final String processedName = replacer.set(player, rawName);
                examNameComponent = MiniMessage.miniMessage().deserialize(processedName);
            } else {
                examNameComponent = Component.empty();
            }
        } else {
            examNameComponent = Component.empty();
        }

        Component title = messageBridge.getComponent(
                player,
                MessageKeys.MESSAGE__EXAM__DIALOG_TITLE,
                Placeholder.component("name", examNameComponent),
                Placeholder.unparsed("index", String.valueOf(index + 1)),
                Placeholder.unparsed("count", String.valueOf(count))
        );

        final DialogBase base =
                DialogBase.builder(title)
                        .body(List.of(DialogBody.plainMessage(bodyContent)))
                        .canCloseWithEscape(true)
                        .build();

        // Use saveExitButton as the dedicated exit action so it appears in the bottom-right slot,
        // while Cancel Exam stays in the main actions grid.
        final DialogType type = DialogType.multiAction(actions, saveExitButton, 2);

        final Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(base)
                .type(type));

        player.showDialog(dialog);
    }

    private void handleSaveExit(@NotNull final Player player) {
        player.closeDialog();
    }

    private void handleAnswer(@NotNull final Player player, final int responseIndex) {
        final Optional<Exam> optionalExam = examiner.retrieveExam(player);
        if (optionalExam.isEmpty()) {
            return;
        }
        final Exam exam = optionalExam.get();
        if (exam.getQuestion().flatMap(q -> q.getResponseAt(responseIndex)).isEmpty()) {
            return;
        }
        final boolean accepted = exam.acceptResponse(responseIndex);
        if (!accepted) {
            return;
        }
        player.closeDialog();
        if (exam.getQuestionIndex() < exam.getData().questions().size()) {
            exam.promptQuestion();
        } else {
            examiner.concludeExam(player);
        }
    }
}
