package com.minecraftcitiesnetwork.exams.paper.config;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * config.yml.
 *
 * @param triggerMaxDistance     how far /exams create and /exams deltrigger look for a block
 * @param disconnectGraceSeconds how long a player may be offline before their attempt is abandoned
 * @param bedrockButtonMaxLength the longest answer, in visible characters, that still fits on a Bedrock button
 * @param treasuryAccount        with Treasury, the SYSTEM account for fees that name no account of their own
 */
@ConfigSerializable
public record ExamsSettings(
        @Setting("trigger-max-distance") int triggerMaxDistance,
        @Setting("disconnect-grace-seconds") long disconnectGraceSeconds,
        @Setting("bedrock-button-max-length") int bedrockButtonMaxLength,
        @Setting("treasury-account") @Required @NotNull String treasuryAccount
) {

    private static final int DEFAULT_TRIGGER_MAX_DISTANCE = 5;
    private static final int DEFAULT_BEDROCK_BUTTON_MAX_LENGTH = 60;

    public ExamsSettings {
        // An absent primitive key deserialises to 0, so 0 means "use the default".
        if (triggerMaxDistance <= 0) {
            triggerMaxDistance = DEFAULT_TRIGGER_MAX_DISTANCE;
        }
        if (bedrockButtonMaxLength <= 0) {
            bedrockButtonMaxLength = DEFAULT_BEDROCK_BUTTON_MAX_LENGTH;
        }
        disconnectGraceSeconds = Math.max(0, disconnectGraceSeconds);
    }
}
