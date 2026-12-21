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
        Assertions.assertEquals(Set.of("dhs.exam.detective", "group.solicitor"), permission.nodes());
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
