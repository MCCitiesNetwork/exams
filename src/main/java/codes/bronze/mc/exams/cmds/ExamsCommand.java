package codes.bronze.mc.exams.cmds;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.PaperCommandManager;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Default;
import co.aikar.commands.annotation.Subcommand;
import co.aikar.commands.annotation.Syntax;
import co.aikar.commands.annotation.Values;
import codes.bronze.mc.exams.Examiner;
import codes.bronze.mc.exams.ExamsPlugin;
import codes.bronze.mc.exams.IExamRegistry;
import codes.bronze.mc.exams.configuration.GlobalSettings;
import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.ExamData;
import codes.bronze.mc.exams.data.Question;
import codes.bronze.mc.exams.lang.MessageKeys;
import codes.bronze.mc.exams.util.Format;
import codes.bronze.mc.exams.util.MessageBridge;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.logging.Level;

@SuppressWarnings("unused")
@CommandAlias("examName|exams")
public final class ExamsCommand extends BaseCommand {

    private static final NumberFormat EXAM_SCORE_FORMAT = new DecimalFormat("###.#%");


    private final IExamRegistry examRegistry;
    private final Examiner examiner;
    private final ExamsPlugin plugin;
    private final MessageBridge messageBridge;
    private final PaperCommandManager manager;
    private final GlobalSettings settings;


    public ExamsCommand(
            final ExamsPlugin plugin,
            final PaperCommandManager manager,
            final IExamRegistry examRegistry,
            final Examiner examiner,
            final GlobalSettings settings,
            final MessageBridge messageBridge
    ) {
        this.plugin = plugin;
        this.messageBridge = messageBridge;
        this.manager = manager;
        this.examRegistry = examRegistry;
        this.examiner = examiner;
        this.settings = settings;
    }

    @CommandPermission("exams.command.show")
    @CommandAlias("show")
    public void showQuestion(final Player player) {
        final Optional<Exam> optionalExam = examiner.retrieveExam(player);
        if (!optionalExam.isPresent()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__NOT_TAKING_EXAM);
            return;
        }
        final Exam exam = optionalExam.get();
        if (!exam.promptQuestion()) {
            // failure to prompt... oopsies
            examiner.concludeExam(player);
        }
    }

    @Default
    @Syntax("<answers>")
    @CommandCompletion("@answers")
    @CommandPermission("exams.command.answer")
    public void answer(final Player player, char letter) {
        final Optional<Exam> optionalExam = examiner.retrieveExam(player);
        if (!optionalExam.isPresent()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__NOT_TAKING_EXAM);
            return;
        }
        final Exam exam = optionalExam.get();

        final OptionalInt index = Format.asResponseIdx(letter);
        if (!index.isPresent()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_CHARACTER);
            return;
        }

        final Optional<Question> question = optionalExam.flatMap(Exam::getQuestion);
        if (!question.isPresent()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_QUESTION);
            return;
        }

        if (!question.get().getResponseAt(index.getAsInt()).isPresent()) {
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

        if (exam.getQuestionIndex() < exam.getData().getQuestions().size()) {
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
        if (target == null || !Tag.SIGNS.isTagged(target.getType())) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__CREATE__NOT_LOOKING_AT_A_SIGN);
            return;
        }


        final Optional<ExamData> exam = examRegistry.findExamByName(examName);
        if (!exam.isPresent()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__CREATE__EXAM_NOT_FOUND, "{provided}", examName);
            return;
        }

        final Optional<String> result = examRegistry.createExamSign(target, exam.get(), player);
        if (!result.isPresent()) {

            messageBridge.sendMessage(player, MessageKeys.MESSAGE__CREATE__SUCCESSFUL);

            return;
        }

        messageBridge.sendMessage(player, MessageKeys.ERROR__CREATE__FAIL, "{reason}", result.get());
    }

    @CommandAlias("delsign")
    @CommandPermission("exams.command.deletesign")
    public void delSign(final Player player) {
        final Block block = player.getTargetBlockExact(settings.deleteSignMaxDistance());
        if (block == null) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__SIGN__NO_SIGN_FOUND);
            return;
        }
        final Optional<String> deletionFailureMessage = examRegistry.removeExamSign(block);
        if (deletionFailureMessage.isPresent()) {
            messageBridge.sendMessage(player, MessageKeys.ERROR__SIGN__NO_SIGN_FOUND);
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
