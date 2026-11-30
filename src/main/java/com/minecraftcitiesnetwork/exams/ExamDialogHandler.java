package com.minecraftcitiesnetwork.exams;

import com.minecraftcitiesnetwork.exams.data.BedrockFormTemplates;
import com.minecraftcitiesnetwork.exams.data.BedrockQuestionForm;
import com.minecraftcitiesnetwork.exams.data.DialogClickKeys;
import com.minecraftcitiesnetwork.exams.data.Exam;
import com.minecraftcitiesnetwork.exams.data.FormData;
import com.minecraftcitiesnetwork.exams.data.Question;
import com.minecraftcitiesnetwork.exams.hook.BedrockFormService;
import com.minecraftcitiesnetwork.exams.lang.MessageKeys;
import com.minecraftcitiesnetwork.exams.hook.Replacer;
import com.minecraftcitiesnetwork.exams.util.MessageBridge;
import com.minecraftcitiesnetwork.exams.util.State;
import com.minecraftcitiesnetwork.exams.yaml.YamlReaderFormData;
import com.google.inject.Inject;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles showing exam questions as Paper dialogs (1.21.7+) and processes
 * answer/exit button clicks via {@link PlayerCustomClickEvent}. Body shows the question
 * and possible answers; buttons select an answer or Save & Exit (close dialog;
 * use /exams show to reopen). Use /exams cancel to cancel the exam.
 *
 * <p>Bedrock players get a native form instead when Floodgate is installed, because the
 * Java dialog layout (bold text, tooltips, button grid) does not carry over to Bedrock.</p>
 *
 * <p>Answer buttons carry a key from {@link DialogClickKeys} instead of a callback. Paper keeps a
 * callback registered for hours after its dialog closes and offers no way to remove it.</p>
 */
public final class ExamDialogHandler implements State, Listener {

    @Inject
    private Examiner examiner;
    @Inject
    private MessageBridge messageBridge;
    @Inject
    private Replacer replacer;
    @Inject
    private BedrockFormService bedrockFormService;
    @Inject
    private ExamsPlugin plugin;
    @Inject
    private YamlReaderFormData formDataReader;

    @Override
    public void load() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void kill() {
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void onDialogClick(@NotNull final PlayerCustomClickEvent event) {
        if (!(event.getCommonConnection() instanceof PlayerGameConnection connection)) {
            return;
        }
        final Player player = connection.getPlayer();
        DialogClickKeys.parseAnswer(event.getIdentifier())
                .ifPresent(click -> handleAnswer(player, click.questionIndex(), click.answerIndex()));
    }

    /**
     * Shows the exam's current question: a native form for Bedrock players, a dialog for everyone else.
     */
    public void showQuestion(@NotNull final Player player, @NotNull final Exam exam, @NotNull final Question question) {
        final ConfigurationSection forms = plugin.getConfig().getConfigurationSection("forms");
        if (bedrockFormService.isBedrockPlayer(player)) {
            showBedrockQuestion(player, exam, question, BedrockFormTemplates.fromConfig(
                    forms == null ? null : forms.getConfigurationSection("bedrock-question")));
        } else {
            formDataReader.read(forms).ifPresent(formData -> showDialogQuestion(player, exam, question, formData));
        }
    }

    /**
     * Builds and shows a dialog for the current question: body text (prompt + answers only, no header/footer)
     * and buttons for each answer plus Save & Exit as the exit action below.
     */
    private void showDialogQuestion(
            @NotNull final Player player,
            @NotNull final Exam exam,
            @NotNull final Question question,
            @NotNull final FormData formData
    ) {
        final int index = exam.getQuestionIndex();
        final int count = exam.getData().questions().size();
        final Component bodyContent = formData.formatBodyForDialogMinimal(player, question);
        final List<ActionButton> actions = new ArrayList<>();

        final List<String> responses = question.getResponse();
        final Component answerTooltip = messageBridge.getComponent(player, MessageKeys.MESSAGE__EXAM__DIALOG_ANSWER_TOOLTIP);
        for (int i = 0; i < responses.size(); i++) {
            final char letter = (char) ('A' + i);
            final Component label = Component.text(String.valueOf(letter), NamedTextColor.YELLOW);
            actions.add(ActionButton.create(
                    label,
                    answerTooltip,
                    120,
                    DialogAction.customClick(DialogClickKeys.answer(index, i), null)
            ));
        }

        final Component saveExitLabel = messageBridge.getComponent(player, MessageKeys.MESSAGE__EXAM__DIALOG_SAVE_EXIT);
        final Component saveExitTooltip = messageBridge.getComponent(player, MessageKeys.MESSAGE__EXAM__DIALOG_SAVE_EXIT_TOOLTIP);
        // A button with no action only closes the dialog, which is all Save & Exit does.
        final ActionButton saveExitButton = ActionButton.create(saveExitLabel, saveExitTooltip, 120, null);

        // Build title from lang with {index}, {count}, and {name} placeholders
        final String rawName = exam.getData().metadata().getName();
        final Component examNameComponent = rawName.isEmpty()
                ? Component.empty()
                : MiniMessage.miniMessage().deserialize(replacer.set(player, rawName));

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

    private void showBedrockQuestion(
            @NotNull final Player player,
            @NotNull final Exam exam,
            @NotNull final Question question,
            @NotNull final BedrockFormTemplates templates
    ) {
        final int index = exam.getQuestionIndex();
        final BedrockQuestionForm form = BedrockQuestionForm.build(
                templates,
                exam.getData().metadata().getName(),
                question,
                index,
                exam.getData().questions().size(),
                text -> replacer.set(player, text)
        );
        // The handler waits until the player responds, so it keeps the id, not the Player.
        final UUID playerId = player.getUniqueId();
        bedrockFormService.sendQuestion(player, form, answer -> {
            final Player respondent = Bukkit.getPlayer(playerId);
            if (respondent != null) {
                handleAnswer(respondent, index, answer);
            }
        });
    }

    /**
     * Records an answer, unless the player has already left the question it was given for.
     *
     * @param questionIndex the question the dialog or form showed when the player answered
     */
    private void handleAnswer(@NotNull final Player player, final int questionIndex, final int responseIndex) {
        final Optional<Exam> optionalExam = examiner.retrieveExam(player);
        if (optionalExam.isEmpty()) {
            return;
        }
        final Exam exam = optionalExam.get();
        // A dialog or form can outlive its question, for example after /exams show opens a second
        // one, and the client chooses what it sends back. Such an answer must not count for a
        // later question.
        if (exam.getQuestionIndex() != questionIndex) {
            return;
        }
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
