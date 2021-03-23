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
import codes.bronze.mc.exams.data.Exam;
import codes.bronze.mc.exams.data.ExamData;
import codes.bronze.mc.exams.data.ExamMeta;
import codes.bronze.mc.exams.data.Question;
import codes.bronze.mc.exams.lang.MessageKeys;
import codes.bronze.mc.exams.util.Format;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.logging.Level;

@SuppressWarnings("unused")
@CommandAlias("exam|exams")
public final class ExamsCommand extends BaseCommand {

    private static final NumberFormat EXAM_SCORE_FORMAT = new DecimalFormat("###.#%");

    private final ExamsPlugin plugin;
    private final PaperCommandManager manager;


    public ExamsCommand(final ExamsPlugin plugin, final PaperCommandManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @CommandPermission("exams.command.show")
    @CommandAlias("show")
    public void showQuestion(final Player player) {
        final Optional<Exam> optionalExam = plugin.getExaminer().retrieveExam(player);
        if (!optionalExam.isPresent()) {
            plugin.sendMessage(player, MessageKeys.ERROR__ANSWER__NOT_TAKING_EXAM);
            return;
        }
        final Exam exam = optionalExam.get();
        if (!exam.promptQuestion()) {
            // failure to prompt... oopsies
            plugin.getExaminer().concludeExam(player);
        }
    }

    @Default
    @Syntax("<answers>")
    @CommandCompletion("@answers")
    @CommandPermission("exams.command.answer")
    public void answer(final Player player, char letter) {
        final Optional<Exam> exam = plugin.getExaminer().retrieveExam(player);
        if (!exam.isPresent()) {
            plugin.sendMessage(player, MessageKeys.ERROR__ANSWER__NOT_TAKING_EXAM);
            return;
        }

        final OptionalInt index = Format.asResponseIdx(letter);
        if (!index.isPresent()) {
            plugin.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_CHARACTER);
            return;
        }

        final Optional<Question> question = exam.flatMap(Exam::getQuestion);
        if (!question.isPresent()) {
            plugin.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_QUESTION);

            return;
        }

        if (!question.get().getResponseAt(index.getAsInt()).isPresent()) {
            plugin.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_LETTER,

                    "{first_letter}", "A", "{final_letter}",
                    question
                            .map(q -> q.getResponse().size() - 1)
                            .flatMap(Format::asResponseLet)
                            .map(Objects::toString)
                            .orElse("Z")
            );

            return;
        }

        final boolean accepted = exam.get().acceptResponse(index.getAsInt());
        if (!accepted) {

            plugin.sendMessage(player, MessageKeys.ERROR__ANSWER__INVALID_QUESTION);

            return; // invalid state
        }

        if (exam.get().getQuestionIndex() < exam.get().getData().getQuestions().size()) {
            exam.get().promptQuestion();
        } else {
            // exam over
            plugin.getExaminer().concludeExam(player);

            final double score = exam.get().calculateScore();
            plugin.sendMessage(player, MessageKeys.MESSAGE__EXAM__SCORE, "{result}", EXAM_SCORE_FORMAT.format(score));

            if (!exam.get().passing()) {

                plugin.sendMessage(player, MessageKeys.MESSAGE__EXAM__FAIL);

                return;
            }

            plugin.sendMessage(player, MessageKeys.MESSAGE__EXAM__PASS);

            plugin.getExaminer().awardPassCommands(exam.get());
        }
    }


    @Syntax("<exam>")
    @Subcommand("create")
    @CommandCompletion("@exams")
    @CommandPermission("exams.command.create")
    public void create(final Player player, @Values("@exams") String examName) {
        final Block target = player.getTargetBlockExact(5);
        if (target == null || !Tag.SIGNS.isTagged(target.getType())) {
            plugin.sendMessage(player, MessageKeys.ERROR__CREATE__NOT_LOOKING_AT_A_SIGN);
            return;
        }


        final Optional<ExamData> exam = plugin.getExaminer().findExamByName(examName);
        if (!exam.isPresent()) {
            plugin.sendMessage(player, MessageKeys.ERROR__CREATE__EXAM_NOT_FOUND, "{provided}", examName);
            return;
        }

        final Optional<String> result = plugin.getExaminer().createExamSign(target, exam.get(), player);
        if (!result.isPresent()) {

            plugin.sendMessage(player, MessageKeys.MESSAGE__CREATE__SUCCESSFUL);

            return;
        }

        plugin.sendMessage(player, MessageKeys.ERROR__CREATE__FAIL, "{reason}", result.get());
    }

    @CommandAlias("delsign")
    @CommandPermission("exams.command.deletesign")
    public void delSign(final Player player) {
        final Examiner examiner = plugin.getExaminer();
        final Block block = player.getTargetBlockExact(plugin.getGlobalSettings().deleteSignMaxDistance());
        if (block == null) {
            plugin.sendMessage(player, MessageKeys.ERROR__SIGN__NO_SIGN_FOUND);
            return;
        }
        final Optional<String> deletionFailureMessage = examiner.deleteExamSign(block);
        if (deletionFailureMessage.isPresent()) {
            plugin.sendMessage(player, MessageKeys.ERROR__SIGN__NO_SIGN_FOUND);
        }
    }


    @Subcommand("reload")
    @CommandPermission("exams.command.reload")
    public void reload(final CommandSender sender) {
        try {
            plugin.reloadPlugin();

            plugin.sendMessage(sender, MessageKeys.MESSAGE__RELOAD__SUCCESSFUL);
        } catch (final Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "failed to reload plugin", ex);

            plugin.sendMessage(sender, MessageKeys.ERROR__RELOAD__FAIL, "{reason}", ex.getMessage());
        }
    }

}
