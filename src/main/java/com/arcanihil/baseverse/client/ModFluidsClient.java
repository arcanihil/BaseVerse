package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.fluid.ModFluids;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Registers client-side visual properties for the Primordial fluid.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class ModFluidsClient {
    private static final ResourceLocation PRIMORDIAL_STILL =
            ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "block/primordial_still");
    private static final ResourceLocation PRIMORDIAL_FLOW =
            ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "block/primordial_flow");

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return PRIMORDIAL_STILL;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return PRIMORDIAL_FLOW;
            }
        }, ModFluids.PRIMORDIAL_FLUID_TYPE.get());
    }
}
