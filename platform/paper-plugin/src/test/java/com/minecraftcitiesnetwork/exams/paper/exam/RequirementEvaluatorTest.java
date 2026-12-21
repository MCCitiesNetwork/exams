package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.requirement.Comparison;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.i18n.TestMessages;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class RequirementEvaluatorTest {

    private final MessageContainer messages = TestMessages.shipped();
    private final RequirementEvaluator evaluator = new RequirementEvaluator(this.messages);

    private record Facts(Set<String> permissions, Map<String, Integer> statistics,
                         Optional<Map<String, String>> placeholders) implements PlayerFacts {

        @Override
        public boolean hasPermission(@NotNull String node) {
            return this.permissions.contains(node);
        }

        @Override
        public @NotNull OptionalInt statistic(@NotNull String statistic) {
            Integer value = this.statistics.get(statistic);
            return value == null ? OptionalInt.empty() : OptionalInt.of(value);
        }

        @Override
        public @NotNull Optional<String> placeholder(@NotNull String text) {
            return this.placeholders.map(values -> values.getOrDefault(text, text));
        }
    }

    private static Facts facts(Set<String> permissions) {
        return new Facts(permissions, Map.of("PLAY_ONE_MINUTE", 72_000), Optional.of(Map.of("%money%", "1,500")));
    }

    private List<String> failures(Facts facts, Requirement... requirements) {
        return this.evaluator.failures(List.of(requirements), facts).stream().map(TestMessages::text).toList();
    }

    @Test
    void anyNodeIsEnoughUnlessAllAreNeeded() {
        Requirement any = new Requirement.PermissionRequirement(Set.of("a", "b"), false, "need a or b");
        Requirement all = new Requirement.PermissionRequirement(Set.of("a", "b"), true, "need a and b");
        Assertions.assertEquals(List.of("need a and b"), failures(facts(Set.of("a")), any, all));
        Assertions.assertEquals(List.of(), failures(facts(Set.of("a", "b")), any, all));
    }

    @Test
    void aBlankMessageFallsBackToTheDefault() {
        Requirement requirement = new Requirement.PermissionRequirement(Set.of("a"), true, " ");
        Assertions.assertEquals(List.of(TestMessages.text(this.messages.messageFor(MessageKeys.REQUIREMENT_NOT_MET))),
                failures(facts(Set.of()), requirement));
    }

    @Test
    void statisticsCompareAndShowPlaytimeInWords() {
        Requirement requirement = new Requirement.StatisticRequirement("PLAY_ONE_MINUTE", Comparison.GREATER_THAN, 72_000,
                "You need <operator> <time-played>, <required> ticks");
        Assertions.assertEquals(List.of("You need greater than 1h 0m, 72000 ticks"), failures(facts(Set.of()), requirement));
        Requirement met = new Requirement.StatisticRequirement("PLAY_ONE_MINUTE", Comparison.GREATER_THAN, 71_999, "x");
        Assertions.assertEquals(List.of(), failures(facts(Set.of()), met));
    }

    @Test
    void placeholdersCompareNumbersWithCommas() {
        Requirement rich = new Requirement.PlaceholderRequirement("%money%", Comparison.GREATER_THAN, "1000", "");
        Requirement richer = new Requirement.PlaceholderRequirement("%money%", Comparison.GREATER_THAN, "2000", "");
        Assertions.assertEquals(List.of(), failures(facts(Set.of()), rich));
        Assertions.assertEquals(List.of(TestMessages.text(this.messages.messageFor(MessageKeys.REQUIREMENT_PLACEHOLDER_NOT_MET,
                        MessageContainer.value("placeholder", "%money%"),
                        MessageContainer.markup("operator", Component.text("greater than")),
                        MessageContainer.value("required", "2000"),
                        MessageContainer.value("actual", "1,500")))),
                failures(facts(Set.of()), richer));
    }

    @Test
    void anActualValueIsNeverParsedAsMarkup() {
        Facts facts = new Facts(Set.of(), Map.of(), Optional.of(Map.of("%nick%", "<red>evil")));
        Requirement requirement = new Requirement.PlaceholderRequirement("%nick%", Comparison.EQUAL, "good", "got <actual>");
        Assertions.assertEquals(List.of("got <red>evil"), failures(facts, requirement));
    }

    @Test
    void anUnresolvedPlaceholderFails() {
        Requirement requirement = new Requirement.PlaceholderRequirement("%unknown%", Comparison.EQUAL, "%unknown%", "nope");
        Assertions.assertEquals(List.of("nope"), failures(facts(Set.of()), requirement));
    }

    @Test
    void withoutPlaceholderApiAPlaceholderRequirementFailsWithItsOwnMessage() {
        Facts facts = new Facts(Set.of(), Map.of(), Optional.empty());
        Requirement requirement = new Requirement.PlaceholderRequirement("%money%", Comparison.GREATER_THAN, "0", "custom");
        Assertions.assertEquals(List.of(TestMessages.text(this.messages.messageFor(MessageKeys.REQUIREMENT_UNAVAILABLE))),
                failures(facts, requirement));
    }

    @Test
    void anInvalidRequirementAlwaysFailsAsMisconfigured() {
        Requirement requirement = new Requirement.InvalidRequirement("driver.meta.predicates", "bad");
        Assertions.assertEquals(List.of(TestMessages.text(this.messages.messageFor(MessageKeys.REQUIREMENT_MISCONFIGURED))),
                failures(facts(Set.of()), requirement));
    }

    @Test
    void anUnreadableStatisticIsUnavailable() {
        Requirement requirement = new Requirement.StatisticRequirement("JUMP", Comparison.GREATER_THAN, 1, "jump");
        Assertions.assertEquals(List.of(TestMessages.text(this.messages.messageFor(MessageKeys.REQUIREMENT_UNAVAILABLE))),
                failures(facts(Set.of()), requirement));
    }
}
