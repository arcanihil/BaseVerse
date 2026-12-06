package com.arcanihil.baseverse;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Custom MobEffects for BaseVerse spells and abilities so active durations display in the HUD.
 */
public class ModEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, BaseVerseMod.MOD_ID);

    public static final Holder<MobEffect> EARTH_GRASP = MOB_EFFECTS.register(
            "earth_grasp",
            () -> new SimpleEffect(MobEffectCategory.BENEFICIAL, 0x4ADE80)
    );

    public static final Holder<MobEffect> FROST_WALK = MOB_EFFECTS.register(
            "frost_walk",
            () -> new SimpleEffect(MobEffectCategory.BENEFICIAL, 0x67E8F9)
    );

    public static void register(IEventBus eventBus) {
        MOB_EFFECTS.register(eventBus);
    }

    private static class SimpleEffect extends MobEffect {
        SimpleEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
