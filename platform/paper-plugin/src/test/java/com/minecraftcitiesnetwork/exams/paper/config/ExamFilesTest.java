package com.minecraftcitiesnetwork.exams.paper.config;

import com.minecraftcitiesnetwork.exams.core.exam.ExamDefinition;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExamFilesTest {

    private static final String EXAM = """
            driver:
              meta:
                name: "Drivers Licence"
                predicates:
                  statistics:
                    statistic: "minecraft:%s"
                    value: 20
                    operator: GREATER_THAN
              responses:
                0: 0
              questions:
                0:
                  question: "Left or right?"
                  response:
                    0: "Left"
            """;

    @TempDir
    Path folder;

    private final List<String> warnings = new ArrayList<>();

    private Map<String, ExamDefinition> load() throws IOException {
        return new ExamFiles(this.folder, name -> ExamFilesTest.class.getResourceAsStream("/" + name),
                Set.of("PLAY_ONE_MINUTE")::contains, this.warnings::add).load();
    }

    @Test
    void theExampleIsCopiedWhenThereIsNoExamsFolderAndItLoads() throws IOException {
        Map<String, ExamDefinition> exams = load();
        Assertions.assertTrue(Files.exists(this.folder.resolve("exams").resolve("example.yml")));
        Assertions.assertFalse(exams.isEmpty());
        Assertions.assertEquals(List.of(), this.warnings);
    }

    @Test
    void anEmptyExamsFolderStaysEmpty() throws IOException {
        Files.createDirectories(this.folder.resolve("exams"));
        Assertions.assertEquals(Map.of(), load());
    }

    @Test
    void aBrokenFileIsSkippedAndTheOthersLoad() throws IOException {
        Path exams = Files.createDirectories(this.folder.resolve("exams"));
        Files.writeString(exams.resolve("driver.yml"), EXAM.formatted("PLAY_ONE_MINUTE"));
        Files.writeString(exams.resolve("broken.yml"), "pilot: [unclosed\n");
        Files.writeString(exams.resolve("notes.txt"), "not an exam");
        Map<String, ExamDefinition> loaded = load();
        Assertions.assertEquals(Set.of("driver"), loaded.keySet());
        Assertions.assertEquals(1, this.warnings.size());
        Assertions.assertTrue(this.warnings.getFirst().contains("broken.yml"), this.warnings.getFirst());
    }

    @Test
    void anInvalidExamIsSkippedWithItsReason() throws IOException {
        Path exams = Files.createDirectories(this.folder.resolve("exams"));
        Files.writeString(exams.resolve("bad.yml"), "pilot:\n  meta:\n    name: Pilot\n");
        Assertions.assertEquals(Map.of(), load());
        Assertions.assertTrue(this.warnings.getFirst().contains("pilot"), this.warnings.getFirst());
        Assertions.assertTrue(this.warnings.getFirst().contains("bad.yml"), this.warnings.getFirst());
    }

    @Test
    void anUnknownStatisticBlocksTheExamWithAWarning() throws IOException {
        Path exams = Files.createDirectories(this.folder.resolve("exams"));
        Files.writeString(exams.resolve("driver.yml"), EXAM.formatted("NOT_A_STATISTIC"));
        ExamDefinition driver = load().get("driver");
        Assertions.assertInstanceOf(Requirement.InvalidRequirement.class, driver.requirements().getFirst());
        Assertions.assertTrue(this.warnings.getFirst().contains("NOT_A_STATISTIC"), this.warnings.getFirst());
    }

    @Test
    void anInvalidRequirementIsWarnedAbout() throws IOException {
        Path exams = Files.createDirectories(this.folder.resolve("exams"));
        Files.writeString(exams.resolve("driver.yml"), EXAM.formatted("PLAY_ONE_MINUTE").replace("GREATER_THAN", "MORE"));
        load();
        Assertions.assertEquals(1, this.warnings.size());
        Assertions.assertTrue(this.warnings.getFirst().contains("MORE"), this.warnings.getFirst());
    }

    @Test
    void aPrerequisiteNoExamHasIsWarnedAbout() throws IOException {
        Path exams = Files.createDirectories(this.folder.resolve("exams"));
        Files.writeString(exams.resolve("driver.yml"), EXAM.formatted("PLAY_ONE_MINUTE")
                .replace("    name: \"Drivers Licence\"\n", "    name: \"Drivers Licence\"\n    need: [learner]\n"));
        Assertions.assertEquals(List.of("learner"), load().get("driver").prerequisites());
        Assertions.assertEquals(1, this.warnings.size());
        Assertions.assertTrue(this.warnings.getFirst().contains("learner"), this.warnings.getFirst());
    }

    @Test
    void theSameIdInTwoFilesKeepsTheFirstAndWarns() throws IOException {
        Path exams = Files.createDirectories(this.folder.resolve("exams"));
        Files.writeString(exams.resolve("a.yml"), EXAM.formatted("PLAY_ONE_MINUTE"));
        Files.writeString(exams.resolve("b.yml"), EXAM.formatted("PLAY_ONE_MINUTE").replace("Drivers Licence", "Copy"));
        Assertions.assertEquals("Drivers Licence", load().get("driver").name());
        Assertions.assertTrue(this.warnings.getFirst().contains("b.yml"), this.warnings.getFirst());
    }
}
