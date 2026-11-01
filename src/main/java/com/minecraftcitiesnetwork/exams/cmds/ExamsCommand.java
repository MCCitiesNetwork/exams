package com.minecraftcitiesnetwork.exams.cmds;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.CommandHelp;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Default;
import co.aikar.commands.annotation.HelpCommand;
import co.aikar.commands.annotation.Subcommand;
import co.aikar.commands.annotation.Syntax;
import co.aikar.commands.annotation.Values;
import com.minecraftcitiesnetwork.exams.Examiner;
import com.minecraftcitiesnetwork.exams.ExamsPlugin;
import com.minecraftcitiesnetwork.exams.IExamRegistry;
import com.minecraftcitiesnetwork.exams.configuration.GlobalSettings;
import com.minecraftcitiesnetwork.exams.data.Exam;
import com.minecraftcitiesnetwork.exams.data.ExamData;
import com.minecraftcitiesnetwork.exams.data.Question;
import com.minecraftcitiesnetwork.exams.hook.EconomyService;
import com.minecraftcitiesnetwork.exams.lang.MessageKeys;
import com.minecraftcitiesnetwork.exams.util.Format;
import com.minecraftcitiesnetwork.exams.util.MessageBridge;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.logging.Level;

@SuppressWarnings("unused")
@CommandAlias("exams")
public final class ExamsCommand extends BaseCommand {

    private static final NumberFormat EXAM_SCORE_FORMAT = new DecimalFormat("###.#%");

    private final IExamRegistry examRegistry;
    private final Examiner examiner;
    private final ExamsPlugin plugin;
    private final MessageBridge messageBridge;
    private final GlobalSettings settings;
    private final EconomyService economyService;


    public ExamsCommand(
            final ExamsPlugin plugin,
            final IExamRegistry examRegistry,
            final Examiner examiner,
            final GlobalSettings settings,
            final MessageBridge messageBridge,
            final EconomyService economyService
    ) {
        this.plugin = plugin;
        this.messageBridge = messageBridge;
        this.examRegistry = examRegistry;
        this.examiner = examiner;
        this.settings = settings;
        this.economyService = economyService;
    }

    @Default
    @Syntax("<answers>")
    @CommandCompletion("@answers")
    @CommandPermission("exams.command.answer")
    @CommandAlias("exams")
    public void baseCommand(final Player sender, char answer) {
        answer(sender, answer);
    }

    @HelpCommand
    private void doHelp(final CommandSender sender, final CommandHelp commandHelp) {
        commandHelp.showHelp();
    }

    @Subcommand("list")
    @CommandAlias("exams.command.list")
    private void listExams(CommandSender commandSender) {
        if (examRegistry.getExams().isEmpty()) {
            commandSender.sendMessage(Component.text("No exams are available.", NamedTextColor.BLUE));
            return;
        }
        List<Component> messages = new ArrayList<>();
        int index = 1;
        messages.add(Component.text("Available Exams: ", NamedTextColor.BLUE));
        for (ExamData exam : examRegistry.getExams()) {
            String name = exam.name();
            Component nameAsComponent = MiniMessage.miniMessage().deserialize(name);
            Component msg = Component.text(index + ") ", NamedTextColor.BLUE).append(nameAsComponent);
            messages.add(msg);
        }
        messages.forEach(commandSender::sendMessage);
    }

    @CommandPermission("exams.command.cancel")
    @Subcommand("cancel")
    public void cancelExam(final Player player) {
        final Exam exam = examiner.cancelExam(player);
        if (exam == null) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__NOT_TAKING_EXAM);
            return;
        }
        messageBridge.sendMessage(player, MessageKeys.MESSAGE__EXAM__CANCELLED);
        if (!exam.getData().metadata().isRefundOnCancel()) {
            messageBridge.sendMessage(player, MessageKeys.MESSAGE__EXAM__CANCEL_NOT_REFUNDED);
            return;
        }
        messageBridge.sendMessage(player, MessageKeys.MESSAGE__EXAM__CANCEL_REFUNDED);
        economyService.deposit(player, exam.getData().metadata().getCost());
    }

    @CommandPermission("exams.command.show")
    @Subcommand("show")
    public void showQuestion(final Player player) {
        final Optional<Exam> optionalExam = examiner.retrieveExam(player);
        if (optionalExam.isEmpty()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__NOT_TAKING_EXAM);
            return;
        }
        final Exam exam = optionalExam.get();
        if (!exam.promptQuestion()) {
            // failure to prompt... oopsies
            examiner.concludeExam(player);
        }
    }

    @Syntax("<answers>")
    @CommandCompletion("@answers")
    @CommandPermission("exams.command.answer")
    @Subcommand("answer")
    public void answer(final Player player, char letter) {
        final Optional<Exam> optionalExam = examiner.retrieveExam(player);
        if (optionalExam.isEmpty()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__NOT_TAKING_EXAM);
            return;
        }
        final Exam exam = optionalExam.get();

        final OptionalInt index = Format.asResponseIdx(letter);
        if (index.isEmpty()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_CHARACTER);
            return;
        }

        final Optional<Question> question = optionalExam.flatMap(Exam::getQuestion);
        if (question.isEmpty()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_QUESTION);
            return;
        }

        if (question.get().getResponseAt(index.getAsInt()).isEmpty()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_LETTER,

                    "{first_letter}", "A", "{final_letter}",
                    question
                            .map(q -> q.getResponse().size() - 1)
                            .flatMap(Format::asResponseLet)
                            .map(Objects::toString)
                            .orElse("Z")
            );

            return;
        }

        final boolean accepted = exam.acceptResponse(index.getAsInt());
        if (!accepted) {

            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_QUESTION);

            return; // invalid state
        }

        if (exam.getQuestionIndex() < exam.getData().questions().size()) {
            exam.promptQuestion();
        } else {
            // examName over
            examiner.concludeExam(player);
        }
    }


    @Syntax("<exam>")
    @Subcommand("create")
    @CommandCompletion("@exams")
    @CommandPermission("exams.command.create")
    public void create(final Player player, @Values("@exams") String examName) {
        final Block target = player.getTargetBlockExact(5);
        if (target == null) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__TRIGGER__NO_TRIGGER_FOUND);
            return;
        }


        final Optional<ExamData> exam = examRegistry.findExamByName(examName);
        if (exam.isEmpty()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__CREATE__EXAM_NOT_FOUND, "{provided}", examName);
            return;
        }

        final Optional<String> result = examRegistry.createExamTrigger(target, exam.get(), player);
        if (result.isEmpty()) {

            messageBridge.sendMessage(player, MessageKeys.MESSAGE__CREATE__SUCCESSFUL);

            return;
        }

        messageBridge.sendMessage(player, MessageKeys.ERROR__CREATE__FAIL, "{reason}", result.get());
    }

    @Subcommand("deltrigger")
    @CommandPermission("exams.command.deletetrigger")
    public void delTrigger(final Player player) {
        final Block block = player.getTargetBlockExact(settings.deleteSignMaxDistance());
        if (block == null) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__TRIGGER__NO_TRIGGER_FOUND);
            return;
        }
        final Optional<String> deletionFailureMessage = examRegistry.removeExamTrigger(block);
        if (deletionFailureMessage.isPresent()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__TRIGGER__NO_TRIGGER_FOUND);
        }
    }


    @Subcommand("reload")
    @CommandPermission("exams.command.reload")
    public void reload(final CommandSender sender) {
        try {
            plugin.reloadPlugin();

            messageBridge.sendMessage(sender, MessageKeys.MESSAGE__RELOAD__SUCCESSFUL);
        } catch (final Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to reload messageBridge", ex);

            messageBridge.sendMessage(sender, MessageKeys.ERROR__RELOAD__FAIL, "{reason}", ex.getMessage());
        }
    }

}
