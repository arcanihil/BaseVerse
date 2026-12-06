package com.arcanihil.baseverse;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common mod configuration for BaseVerse, editable in-game via the Mods -> Config screen.
 */
public class BaseVerseConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CREATION_SPREAD_ENABLED;
    public static final ModConfigSpec.IntValue CREATION_MAX_PER_TICK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("creation");

        CREATION_SPREAD_ENABLED = builder
                .comment("Enable or disable spreading of Foundation: Creation blocks.")
                .translation("config.baseverse.creation_spread_enabled")
                .define("creationSpreadEnabled", true);

        CREATION_MAX_PER_TICK = builder
                .comment("Maximum number of Foundation: Creation blocks that can be generated per tick across the world.")
                .translation("config.baseverse.creation_max_per_tick")
                .defineInRange("creationMaxPerTick", 5, 0, 1000);

        builder.pop();
        SPEC = builder.build();
    }
}
