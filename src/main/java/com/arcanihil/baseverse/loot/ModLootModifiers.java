package com.arcanihil.baseverse.loot;

import com.arcanihil.baseverse.BaseVerseMod;
import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Registry holder for BaseVerse Global Loot Modifier serializers.
 */
public class ModLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, BaseVerseMod.MOD_ID);

    public static final Supplier<MapCodec<AddChanceItemModifier>> ADD_CHANCE_ITEM =
            SERIALIZERS.register("add_chance_item", () -> AddChanceItemModifier.CODEC);

    public static void register(IEventBus eventBus) {
        SERIALIZERS.register(eventBus);
    }
}
