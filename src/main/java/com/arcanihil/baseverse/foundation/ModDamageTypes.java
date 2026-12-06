package com.arcanihil.baseverse.foundation;

import com.arcanihil.baseverse.BaseVerseMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

import java.util.EnumMap;
import java.util.Map;

/**
 * Custom DamageTypes for each of the Nine Foundations.
 */
public class ModDamageTypes {
    private static final Map<Foundation, ResourceKey<DamageType>> KEYS = new EnumMap<>(Foundation.class);

    static {
        for (Foundation f : Foundation.values()) {
            KEYS.put(f, ResourceKey.create(
                    Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "foundation_" + f.getSerializedName())
            ));
        }
    }

    public static DamageSource of(Level level, Foundation foundation) {
        ResourceKey<DamageType> key = KEYS.get(foundation);
        return level.damageSources().source(key);
    }
}
