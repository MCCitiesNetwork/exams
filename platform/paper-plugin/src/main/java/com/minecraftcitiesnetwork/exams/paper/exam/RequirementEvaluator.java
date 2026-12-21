package com.minecraftcitiesnetwork.exams.paper.exam;

import com.minecraftcitiesnetwork.exams.core.requirement.Comparison;
import com.minecraftcitiesnetwork.exams.core.requirement.PlaceholderValues;
import com.minecraftcitiesnetwork.exams.core.requirement.Requirement;
import com.minecraftcitiesnetwork.exams.paper.i18n.MessageKeys;
import com.minecraftcitiesnetwork.exams.paper.screen.Durations;
import com.minecraftcitiesnetwork.exams.paper.screen.ExamText;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import io.papermc.paper.util.Tick;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;

/**
 * Checks an exam's requirements and words each one that fails. A requirement that cannot be
 * checked fails: an exam never silently loses a requirement.
 */
public final class RequirementEvaluator {

    private static final String PLAY_ONE_MINUTE = "PLAY_ONE_MINUTE";

    private final MessageContainer messages;

    public RequirementEvaluator(@NotNull MessageContainer messages) {
        this.messages = messages;
    }

    /** @return one message per failed requirement, in file order */
    public @NotNull List<Component> failures(@NotNull List<Requirement> requirements, @NotNull PlayerFacts facts) {
        List<Component> failures = new ArrayList<>();
        for (Requirement requirement : requirements) {
            failure(requirement, facts).ifPresent(failures::add);
        }
        return failures;
    }

    private @NotNull Optional<Component> failure(@NotNull Requirement requirement, @NotNull PlayerFacts facts) {
        return switch (requirement) {
            case Requirement.PermissionRequirement permission -> {
                boolean met = permission.all()
                        ? permission.nodes().stream().allMatch(facts::hasPermission)
                        : permission.nodes().stream().anyMatch(facts::hasPermission);
                yield met ? Optional.empty() : Optional.of(examMessage(permission.message(), MessageKeys.REQUIREMENT_NOT_MET));
            }
            case Requirement.StatisticRequirement statistic -> {
                OptionalInt actual = facts.statistic(statistic.statistic());
                if (actual.isEmpty()) {
                    yield Optional.of(this.messages.messageFor(MessageKeys.REQUIREMENT_UNAVAILABLE));
                }
                if (statistic.comparison().test(Integer.compare(actual.getAsInt(), statistic.value()))) {
                    yield Optional.empty();
                }
                List<TagResolver> resolvers = new ArrayList<>(List.of(
                        operator(statistic.comparison()),
                        MessageContainer.value("required", String.valueOf(statistic.value())),
                        MessageContainer.value("actual", String.valueOf(actual.getAsInt()))));
                if (statistic.statistic().equals(PLAY_ONE_MINUTE)) {
                    resolvers.add(MessageContainer.markup("time-played", Durations.format(this.messages,
                            Tick.of(statistic.value()))));
                }
                yield Optional.of(examMessage(statistic.message(), MessageKeys.REQUIREMENT_NOT_MET,
                        resolvers.toArray(TagResolver[]::new)));
            }
            case Requirement.PlaceholderRequirement placeholder -> placeholderFailure(placeholder, facts);
            case Requirement.InvalidRequirement ignored ->
                    Optional.of(this.messages.messageFor(MessageKeys.REQUIREMENT_MISCONFIGURED));
        };
    }

    private @NotNull Optional<Component> placeholderFailure(@NotNull Requirement.PlaceholderRequirement placeholder,
                                                            @NotNull PlayerFacts facts) {
        Optional<String> resolved = facts.placeholder(placeholder.placeholder());
        if (resolved.isEmpty()) {
            return Optional.of(this.messages.messageFor(MessageKeys.REQUIREMENT_UNAVAILABLE));
        }
        String actual = resolved.get().trim();
        // PlaceholderAPI hands the text back unchanged when no expansion knows it.
        boolean unresolved = actual.equals(placeholder.placeholder().trim());
        if (!unresolved && PlaceholderValues.matches(actual, placeholder.comparison(), placeholder.value())) {
            return Optional.empty();
        }
        return Optional.of(examMessage(placeholder.message(), MessageKeys.REQUIREMENT_PLACEHOLDER_NOT_MET,
                MessageContainer.value("placeholder", placeholder.placeholder()),
                operator(placeholder.comparison()),
                MessageContainer.value("required", placeholder.value()),
                MessageContainer.value("actual", actual)));
    }

    private @NotNull TagResolver operator(@NotNull Comparison comparison) {
        String key = switch (comparison) {
            case GREATER_THAN -> MessageKeys.REQUIREMENT_OPERATOR_GREATER_THAN;
            case EQUAL -> MessageKeys.REQUIREMENT_OPERATOR_EQUAL;
            case LESS_THAN -> MessageKeys.REQUIREMENT_OPERATOR_LESS_THAN;
        };
        return MessageContainer.markup("operator", this.messages.messageFor(key));
    }

    /**
     * The exam file's own message, or {@code fallback} when it has none. The exam's text is
     * operator-written MiniMessage; every value goes in through {@link MessageContainer#value},
     * so a placeholder's result is never parsed as markup.
     */
    private @NotNull Component examMessage(@NotNull String message, @NotNull String fallback, @NotNull TagResolver... resolvers) {
        if (message.isBlank()) {
            return this.messages.messageFor(fallback, resolvers);
        }
        // The prefix is rendered only when the message uses it.
        TagResolver prefix = TagResolver.resolver("prefix",
                (arguments, context) -> Tag.selfClosingInserting(this.messages.messageFor("prefix")));
        return ExamText.of(message, TagResolver.builder().resolver(prefix).resolvers(resolvers).build());
    }
}
