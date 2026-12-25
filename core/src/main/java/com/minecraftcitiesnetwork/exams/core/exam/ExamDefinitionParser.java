package com.minecraftcitiesnetwork.exams.core.exam;

import com.minecraftcitiesnetwork.exams.core.config.ConfigPaths;
import com.minecraftcitiesnetwork.exams.core.requirement.Comparison;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

/**
 * Reads exam files. The keys are the operator's (one map entry per exam, per question, per
 * predicate), so they are read by hand rather than through a settings record. The format is the
 * one 1.x used, with new optional keys in kebab-case.
 */
public final class ExamDefinitionParser {

    private static final Pattern PREDICATE_KEY = Pattern.compile("(permission|statistics|placeholder)(-\\d+)?");

    /**
     * 1.x filled these by text replacement. Exam messages now use MiniMessage placeholders, and
     * old files are rewritten on read. Only these five names: other %...% text is PlaceholderAPI.
     */
    private static final Map<String, String> LEGACY_PLACEHOLDERS = Map.of(
            "%required%", "<required>",
            "%operator%", "<operator>",
            "%actual%", "<actual>",
            "%placeholder%", "<placeholder>",
            "%time_played%", "<time-played>");

    private ExamDefinitionParser() {
    }

    /**
     * Every exam in one file: each top-level key is an exam id.
     *
     * @param knownStatistic whether the server has a statistic by that name that Exams can read; a
     *                       requirement on any other becomes an {@link Requirement.InvalidRequirement}
     */
    public static @NotNull List<ParsedExam> parseAll(@NotNull ConfigurationNode root,
                                                     @NotNull Predicate<String> knownStatistic) {
        List<ParsedExam> exams = new ArrayList<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : root.childrenMap().entrySet()) {
            exams.add(parse(String.valueOf(entry.getKey()), entry.getValue(), knownStatistic));
        }
        return exams;
    }

    public static @NotNull ParsedExam parse(@NotNull String id, @NotNull ConfigurationNode node,
                                            @NotNull Predicate<String> knownStatistic) {
        try {
            return new ParsedExam.Valid(read(id, node, knownStatistic));
        } catch (InvalidExamException ex) {
            return new ParsedExam.Invalid(id, ex.getMessage());
        }
    }

    private static @NotNull ExamDefinition read(@NotNull String id, @NotNull ConfigurationNode node,
                                               @NotNull Predicate<String> knownStatistic) {
        ConfigurationNode meta = node.node("meta");
        List<Question> questions = questions(node);
        int perAttempt = wholeOrNone(meta, "questions-per-attempt");
        if (perAttempt > questions.size()) {
            throw new InvalidExamException("meta.questions-per-attempt is " + perAttempt + " but the exam has "
                    + questions.size() + " questions");
        }
        int cooldown = wholeOrNone(meta, "retake-cooldown-seconds");
        int timeLimit = wholeOrNone(meta, "time-limit-seconds");
        double cost = numberOrNone(meta, "cost").doubleValue();
        if (Double.isInfinite(cost)) {
            throw new InvalidExamException("meta.cost is too large");
        }
        return new ExamDefinition(
                id,
                meta.node("name").getString(""),
                cost,
                passPercentage(meta.node("min_pass_score")),
                strings(meta.node("need")),
                requirements(meta.node("predicates"), knownStatistic),
                meta.node("refund-on-cancel").getBoolean(false),
                feeAccount(meta),
                perAttempt,
                meta.node("shuffle-answers").getBoolean(false),
                cooldown,
                timeLimit,
                rewards(node.node("rewards")),
                strings(node.node("take_cmds")),
                strings(node.node("pass_cmds")),
                questions);
    }

    private static @Nullable String feeAccount(@NotNull ConfigurationNode meta) {
        String account = meta.node("fee-account").getString();
        if (account == null) {
            account = meta.node("administrator").getString();
        }
        return account == null || account.isBlank() ? null : account.trim();
    }

    /** 1.x accepted {@code 79} and {@code 100.0%}; a missing mark means every question must be right. */
    private static double passPercentage(@NotNull ConfigurationNode node) {
        String raw = node.getString();
        if (raw == null || raw.isBlank()) {
            return 100;
        }
        String number = raw.trim().endsWith("%") ? raw.trim().substring(0, raw.trim().length() - 1) : raw;
        BigDecimal mark = number("meta.min_pass_score", number);
        if (mark.signum() < 0) {
            // 1.x took -1 as "nobody passes"; 0 and less mean everybody does.
            throw new InvalidExamException("meta.min_pass_score must not be negative; for an exam nobody can pass, use 101");
        }
        return mark.doubleValue();
    }

    /**
     * A number in {@code meta}, 0 when left out. Configurate reads one it cannot parse as 0, and 0
     * means a free exam or no limit, so text that is not a number is refused instead.
     */
    private static @NotNull BigDecimal numberOrNone(@NotNull ConfigurationNode meta, @NotNull String key) {
        ConfigurationNode node = meta.node(key);
        if (node.raw() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal value = number("meta." + key, node.getString());
        if (value.signum() < 0) {
            throw new InvalidExamException("meta." + key + " must not be negative");
        }
        return value;
    }

    private static int wholeOrNone(@NotNull ConfigurationNode meta, @NotNull String key) {
        return whole("meta." + key, numberOrNone(meta, key));
    }

    /** @param raw null when the node holds a list or a section */
    private static @NotNull BigDecimal number(@NotNull String name, @Nullable String raw) {
        try {
            // Unlike Double.parseDouble, this refuses NaN and infinity.
            return new BigDecimal(raw == null ? "" : raw.trim());
        } catch (NumberFormatException ex) {
            throw new InvalidExamException(name + " is not a number: " + raw);
        }
    }

    private static int whole(@NotNull String name, @NotNull BigDecimal value) {
        try {
            return value.intValueExact();
        } catch (ArithmeticException ex) {
            throw new InvalidExamException(name + " must be a whole number up to " + Integer.MAX_VALUE + ", not " + value);
        }
    }

    /**
     * Questions in file order, each paired with the entry at the same position under
     * {@code responses}. 1.x paired them by position, and production files rely on it: one
     * numbers its only question 1 and its answer 0.
     */
    private static @NotNull List<Question> questions(@NotNull ConfigurationNode node) {
        List<ConfigurationNode> responses = new ArrayList<>(node.node("responses").childrenMap().values());
        Map<Object, ? extends ConfigurationNode> entries = node.node("questions").childrenMap();
        int count = entries.size();
        if (count == 0) {
            throw new InvalidExamException("the exam has no questions");
        }
        if (responses.size() != count) {
            throw new InvalidExamException("questions has " + count + " entries but responses has " + responses.size());
        }
        List<Question> questions = new ArrayList<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : entries.entrySet()) {
            Object key = entry.getKey();
            ConfigurationNode question = entry.getValue();
            String prompt = question.node("question").getString();
            if (prompt == null) {
                throw new InvalidExamException("questions." + key + " has no question");
            }
            List<String> answers = new ArrayList<>();
            for (ConfigurationNode answer : question.node("response").childrenMap().values()) {
                answers.add(answer.getString(""));
            }
            if (answers.isEmpty() || answers.size() > AnswerLetters.MAX_ANSWERS) {
                throw new InvalidExamException("questions." + key + " needs 1 to " + AnswerLetters.MAX_ANSWERS + " answers");
            }
            ConfigurationNode correctNode = responses.get(questions.size());
            int correct = correctNode.getInt(-1);
            if (correct < 0 || correct >= answers.size()) {
                throw new InvalidExamException("responses." + correctNode.key() + " is " + correctNode.getString()
                        + " but question " + key + " has " + answers.size() + " answers");
            }
            questions.add(new Question(prompt, answers, correct, question.node("shuffle").getBoolean(true)));
        }
        return questions;
    }

    private static @NotNull Rewards rewards(@NotNull ConfigurationNode node) {
        return new Rewards(strings(node.node("add-groups")), strings(node.node("remove-groups")),
                strings(node.node("clear-tracks")), strings(node.node("permissions")));
    }

    /** A list of strings, without blanks: 1.x files hold {@code take_cmds: [""]} to mean none. */
    private static @NotNull List<String> strings(@NotNull ConfigurationNode node) {
        try {
            List<String> values = node.getList(String.class, List.of());
            return values.stream().filter(value -> value != null && !value.isBlank()).toList();
        } catch (SerializationException ex) {
            throw new InvalidExamException(ConfigPaths.dotted(node) + " must be a list of text");
        }
    }

    private static @NotNull List<Requirement> requirements(@NotNull ConfigurationNode predicates,
                                                          @NotNull Predicate<String> knownStatistic) {
        List<Requirement> requirements = new ArrayList<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : predicates.childrenMap().entrySet()) {
            requirements.add(requirement(String.valueOf(entry.getKey()), entry.getValue(), knownStatistic));
        }
        return requirements;
    }

    private static @NotNull Requirement requirement(@NotNull String key, @NotNull ConfigurationNode node,
                                                    @NotNull Predicate<String> knownStatistic) {
        String path = ConfigPaths.dotted(node);
        Matcher matcher = PREDICATE_KEY.matcher(key);
        if (!matcher.matches()) {
            return new Requirement.InvalidRequirement(path, "unknown predicate; expected permission, statistics or placeholder");
        }
        String message = legacy(node.node("error-message").getString(""));
        try {
            return switch (matcher.group(1)) {
                case "permission" -> new Requirement.PermissionRequirement(requiredNodes(node),
                        node.node("inclusive").getBoolean(false), message);
                case "statistics" -> new Requirement.StatisticRequirement(
                        statistic(required(node, "statistic"), knownStatistic), comparison(node),
                        whole("value", number("value", required(node, "value"))), message);
                default -> new Requirement.PlaceholderRequirement(
                        required(node, "placeholder"), comparison(node), required(node, "value"), message);
            };
        } catch (InvalidExamException ex) {
            return new Requirement.InvalidRequirement(path, ex.getMessage());
        }
    }

    /** An empty list would be met by everyone when all of it is needed, and by no one otherwise. */
    private static @NotNull Set<String> requiredNodes(@NotNull ConfigurationNode node) {
        Set<String> nodes = new LinkedHashSet<>(strings(node.node("required-nodes")));
        if (nodes.isEmpty()) {
            throw new InvalidExamException("required-nodes is missing or empty");
        }
        return nodes;
    }

    private static @NotNull String required(@NotNull ConfigurationNode node, @NotNull String key) {
        String value = node.node(key).getString();
        if (value == null || value.isBlank()) {
            throw new InvalidExamException(key + " is missing");
        }
        return value;
    }

    private static @NotNull Comparison comparison(@NotNull ConfigurationNode node) {
        String raw = required(node, "operator");
        Optional<Comparison> comparison = Comparison.parse(raw);
        return comparison.orElseThrow(() -> new InvalidExamException(
                "operator " + raw + " is not GREATER_THAN, EQUAL or LESS_THAN"));
    }

    /** {@code minecraft:PLAY_ONE_MINUTE} and {@code play_one_minute} both name {@code PLAY_ONE_MINUTE}. */
    private static @NotNull String statistic(@NotNull String raw, @NotNull Predicate<String> knownStatistic) {
        String name = (raw.contains(":") ? raw.substring(raw.indexOf(':') + 1) : raw).trim().toUpperCase(Locale.ROOT);
        if (!knownStatistic.test(name)) {
            throw new InvalidExamException(name + " is not a statistic Exams can read");
        }
        return name;
    }

    private static @NotNull String legacy(@NotNull String message) {
        String result = message;
        for (Map.Entry<String, String> entry : LEGACY_PLACEHOLDERS.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }

    /** Ends reading one exam; the message becomes {@link ParsedExam.Invalid#reason()}. */
    private static final class InvalidExamException extends RuntimeException {

        InvalidExamException(@NotNull String message) {
            super(message, null, false, false);
        }
    }
}
