package com.minecraftcitiesnetwork.exams.paper.config;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * config.yml.
 *
 * @param blockMaxDistance     how far /exams create and /exams remove look for a block
 * @param disconnectGraceSeconds how long a player may be offline before their attempt is abandoned
 * @param bedrockButtonMaxLength the longest answer, in visible characters, that still fits on a Bedrock button
 * @param treasuryAccount        with Treasury, the SYSTEM account for fees that name no account of their own
 */
@ConfigSerializable
public record ExamsSettings(
        @Setting("block-max-distance") int blockMaxDistance,
        @Setting("disconnect-grace-seconds") long disconnectGraceSeconds,
        @Setting("bedrock-button-max-length") int bedrockButtonMaxLength,
        @Setting("treasury-account") @Required @NotNull String treasuryAccount
) {

    public ExamsSettings {
        if (blockMaxDistance < 1) {
            throw new IllegalArgumentException("block-max-distance must be at least 1");
        }
        if (disconnectGraceSeconds < 0) {
            throw new IllegalArgumentException("disconnect-grace-seconds must not be negative");
        }
        if (bedrockButtonMaxLength < 1) {
            throw new IllegalArgumentException("bedrock-button-max-length must be at least 1");
        }
    }
}
