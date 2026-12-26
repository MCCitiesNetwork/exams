package com.minecraftcitiesnetwork.exams.core.exam;

import com.minecraftcitiesnetwork.exams.core.requirement.Comparison;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

class ExamDefinitionParserTest {

    private static Map<String, ParsedExam> parse(String file) throws IOException, URISyntaxException {
        return parse(file, statistic -> true);
    }

    private static Map<String, ParsedExam> parse(String file, Predicate<String> knownStatistic)
            throws IOException, URISyntaxException {
        URL url = ExamDefinitionParserTest.class.getResource("/exams/" + file);
        Assertions.assertNotNull(url, file);
        ConfigurationNode root = YamlConfigurationLoader.builder().path(Path.of(url.toURI())).build().load();
        Map<String, ParsedExam> byId = new HashMap<>();
        for (ParsedExam parsed : ExamDefinitionParser.parseAll(root, knownStatistic)) {
            byId.put(parsed.id(), parsed);
        }
        return byId;
    }

    /** One exam whose {@code meta} holds {@code lines}, each indented by the caller past the first level. */
    private static ParsedExam withMeta(String... lines) throws IOException {
        String yaml = "driver:\n  meta:\n    name: Driver\n    " + String.join("\n    ", lines)
                + "\n  responses: {0: 0}\n  questions: {0: {question: One, response: {0: A}}}\n";
        ConfigurationNode root = YamlConfigurationLoader.builder().buildAndLoadString(yaml);
        return ExamDefinitionParser.parseAll(root, statistic -> true).getFirst();
    }

    private static void assertRefused(String key, String line) throws IOException {
        ParsedExam.Invalid invalid = Assertions.assertInstanceOf(ParsedExam.Invalid.class, withMeta(line), line);
        Assertions.assertTrue(invalid.reason().contains("meta." + key), invalid.reason());
    }

    private static ExamDefinition valid(Map<String, ParsedExam> exams, String id) {
        ParsedExam parsed = exams.get(id);
        if (parsed instanceof ParsedExam.Invalid invalid) {
            Assertions.fail(id + " is invalid: " + invalid.reason());
        }
        return ((ParsedExam.Valid) parsed).exam();
    }

    private static String invalidReason(Map<String, ParsedExam> exams, String id) {
        return Assertions.assertInstanceOf(ParsedExam.Invalid.class, exams.get(id), id).reason();
    }

    @Test
    void aProductionShapedFileReadsEveryField() throws Exception {
        ExamDefinition driver = valid(parse("legacy.yml"), "driver");
        Assertions.assertEquals("Drivers Licence", driver.name());
        Assertions.assertEquals(79, driver.passPercentage());
        Assertions.assertEquals(50, driver.cost());
        Assertions.assertEquals("GovEducation", driver.feeAccount());
        Assertions.assertEquals(List.of("basic"), driver.prerequisites());
        Assertions.assertEquals(List.of(), driver.takeCommands(), "a blank command is dropped");
        Assertions.assertEquals(2, driver.passCommands().size());
        Assertions.assertEquals(3, driver.questions().size());
        Assertions.assertEquals(1, driver.questions().get(0).correct());
        Assertions.assertEquals(5, driver.questions().get(1).correct());
        Assertions.assertEquals(6, driver.questions().get(1).answers().size());
        Assertions.assertEquals("%player_name%", driver.questions().get(2).answers().get(0));
        Assertions.assertEquals(0, driver.questionsPerAttempt());
        Assertions.assertFalse(driver.shuffleAnswers());
        Assertions.assertTrue(driver.rewards().isEmpty());
    }

    @Test
    void legacyPercentPlaceholdersBecomeMiniMessagePlaceholders() throws Exception {
        ExamDefinition driver = valid(parse("legacy.yml"), "driver");
        Requirement.StatisticRequirement statistic = driver.requirements().stream()
                .filter(Requirement.StatisticRequirement.class::isInstance)
                .map(Requirement.StatisticRequirement.class::cast)
                .findFirst().orElseThrow();
        Assertions.assertEquals("PLAY_ONE_MINUTE", statistic.statistic());
        Assertions.assertEquals(Comparison.GREATER_THAN, statistic.comparison());
        Assertions.assertEquals(432000, statistic.value());
        Assertions.assertEquals("<red>You need to have <operator> <time-played> played</red>", statistic.message());
    }

    @Test
    void permissionRequirementsKeepTheirNodesAndLiteralTags() throws Exception {
        ExamDefinition driver = valid(parse("legacy.yml"), "driver");
        Requirement.PermissionRequirement permission = driver.requirements().stream()
                .filter(Requirement.PermissionRequirement.class::isInstance)
                .map(Requirement.PermissionRequirement.class::cast)
                .findFirst().orElseThrow();
        Assertions.assertEquals(Set.of("example.job.detective", "group.solicitor"), permission.nodes());
        Assertions.assertTrue(permission.all());
        Assertions.assertEquals("<red>Please resign from one job by doing /quit <job>.", permission.message());
    }

    @Test
    void responsesPairWithQuestionsByPositionNotByKey() throws Exception {
        ExamDefinition offset = valid(parse("legacy.yml"), "offset");
        Assertions.assertEquals(1, offset.questions().get(0).correct());
    }

    @Test
    void aPercentSignedPassMarkIsRead() throws Exception {
        Assertions.assertEquals(100, valid(parse("legacy.yml"), "percent").passPercentage());
    }

    @Test
    void theNewKeysAreReadAndFeeAccountWinsOverAdministrator() throws Exception {
        ExamDefinition pooled = valid(parse("new-keys.yml"), "pooled");
        Assertions.assertEquals("DCGovernment", pooled.feeAccount());
        Assertions.assertEquals(25.5, pooled.cost());
        Assertions.assertTrue(pooled.refundOnCancel());
        Assertions.assertEquals(1, pooled.questionsPerAttempt());
        Assertions.assertTrue(pooled.shuffleAnswers());
        Assertions.assertEquals(86400, pooled.retakeCooldownSeconds());
        Assertions.assertEquals(600, pooled.timeLimitSeconds());
        Assertions.assertEquals(new Rewards(List.of("driver"), List.of("immigrant"), List.of("professions"),
                List.of("some.node")), pooled.rewards());
        Assertions.assertTrue(pooled.questions().get(0).shuffle());
        Assertions.assertFalse(pooled.questions().get(1).shuffle());
        Assertions.assertEquals(2, pooled.requirements().size());
        Requirement.PlaceholderRequirement placeholder = (Requirement.PlaceholderRequirement) pooled.requirements().get(1);
        Assertions.assertEquals("<red>Be in <required>, not <actual>.", placeholder.message());
    }

    @Test
    void examsWithMistakesAreInvalidAndSayWhy() throws Exception {
        Map<String, ParsedExam> exams = parse("broken.yml");
        Assertions.assertTrue(invalidReason(exams, "missing-response").contains("1"));
        Assertions.assertTrue(invalidReason(exams, "answer-out-of-range").contains("3"));
        Assertions.assertTrue(invalidReason(exams, "negative-cooldown").contains("retake-cooldown-seconds"));
        Assertions.assertTrue(invalidReason(exams, "pool-too-large").contains("questions-per-attempt"));
        Assertions.assertTrue(invalidReason(exams, "no-questions").contains("questions"));
    }

    @Test
    void aNumberThatCannotBeReadIsRefusedRatherThanTakenAsNone() throws Exception {
        for (String cost : List.of("\"4,000\"", "$4000", "free", "[50]", ".nan", ".inf", "\"1e999\"", "\"\"", "-1")) {
            assertRefused("cost", "cost: " + cost);
        }
        for (String key : List.of("questions-per-attempt", "retake-cooldown-seconds", "time-limit-seconds")) {
            for (String value : List.of("10m", "1.5", "99999999999", "-1")) {
                assertRefused(key, key + ": " + value);
            }
        }
        assertRefused("min_pass_score", "min_pass_score: .nan");
        assertRefused("min_pass_score", "min_pass_score: most");
        // 1.x's "nobody passes", which would now pass everybody.
        assertRefused("min_pass_score", "min_pass_score: -1");
    }

    @Test
    void numbersInQuotesOrLeftEmptyAreStillRead() throws Exception {
        ExamDefinition quoted = Assertions.assertInstanceOf(ParsedExam.Valid.class,
                withMeta("cost: \" 4000.50 \"", "time-limit-seconds: \"600\"", "retake-cooldown-seconds: 60.0")).exam();
        Assertions.assertEquals(4000.5, quoted.cost());
        Assertions.assertEquals(600, quoted.timeLimitSeconds());
        Assertions.assertEquals(60, quoted.retakeCooldownSeconds());
        ExamDefinition empty = Assertions.assertInstanceOf(ParsedExam.Valid.class, withMeta("cost:")).exam();
        Assertions.assertEquals(0, empty.cost());
    }

    @Test
    void aRequirementThatWouldLetEveryoneThroughIsInvalid() throws Exception {
        for (String predicate : List.of(
                "statistics: {statistic: JUMP, operator: GREATER_THAN, value: \"72,000\"}",
                "statistics: {statistic: JUMP, operator: GREATER_THAN, value: 1.5}",
                "statistics: {statistic: JUMP, operator: GREATER_THAN}",
                "permission: {inclusive: true}",
                "permission: {inclusive: true, required-nodes: []}",
                "permission: {required-nodes: [\"\"]}")) {
            ExamDefinition exam = Assertions.assertInstanceOf(ParsedExam.Valid.class,
                    withMeta("predicates:", "  " + predicate)).exam();
            Assertions.assertInstanceOf(Requirement.InvalidRequirement.class, exam.requirements().getFirst(), predicate);
        }
    }

    @Test
    void aBadPredicateBlocksOnlyItsExam() throws Exception {
        ExamDefinition exam = valid(parse("broken.yml"), "bad-predicates");
        Assertions.assertEquals(2, exam.requirements().size());
        for (Requirement requirement : exam.requirements()) {
            Assertions.assertInstanceOf(Requirement.InvalidRequirement.class, requirement);
        }
    }

    @Test
    void aStatisticTheServerCannotReadBecomesAnInvalidRequirement() throws Exception {
        ExamDefinition driver = valid(parse("legacy.yml", statistic -> false), "driver");
        Requirement.InvalidRequirement invalid = Assertions.assertInstanceOf(Requirement.InvalidRequirement.class,
                driver.requirements().getFirst());
        Assertions.assertTrue(invalid.reason().contains("PLAY_ONE_MINUTE"), invalid.reason());
    }

    @Test
    void theFeeIsRoundedHalfUpToCentsOnce() {
        Assertions.assertEquals(12.35, Exams.withCost(12.345).cost());
        Assertions.assertEquals(0.0, Exams.withCost(0.004).cost());
    }
}
