package com.arcanihil.baseverse;

import net.minecraft.world.level.GameRules;

/**
 * Custom Minecraft GameRules for BaseVerse.
 */
public class ModGameRules {
    public static GameRules.Key<GameRules.BooleanValue> CREATION_SPREAD;
    public static GameRules.Key<GameRules.IntegerValue> CREATION_MAX_PER_TICK;

    public static void register() {
        CREATION_SPREAD = GameRules.register(
                "baseverseCreationSpread",
                GameRules.Category.MISC,
                GameRules.BooleanValue.create(true)
        );
        CREATION_MAX_PER_TICK = GameRules.register(
                "baseverseCreationMaxPerTick",
                GameRules.Category.MISC,
                GameRules.IntegerValue.create(5)
        );
    }
}
