package com.arcanihil.baseverse.foundation;

import com.arcanihil.baseverse.BaseVerseMod;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Custom item data components for BaseVerse.
 */
public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BaseVerseMod.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Foundation>> FOUNDATION =
            DATA_COMPONENTS.registerComponentType("foundation", builder -> builder
                    .persistent(Foundation.CODEC)
                    .networkSynchronized(Foundation.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> CASTER_MARK =
            DATA_COMPONENTS.registerComponentType("caster_mark", builder -> builder
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static void register(IEventBus eventBus) {
        DATA_COMPONENTS.register(eventBus);
    }
}
