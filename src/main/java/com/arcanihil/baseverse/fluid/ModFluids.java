package com.arcanihil.baseverse.fluid;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registry holder for the Primordial ("Первичность") fluid and its FluidType.
 */
public class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, BaseVerseMod.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, BaseVerseMod.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> PRIMORDIAL_FLUID_TYPE = FLUID_TYPES.register(
            "primordial",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("block.baseverse.foundation_primordial")
                    .lightLevel(8)
                    .density(3000)
                    .viscosity(6000)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA))
    );

    public static final DeferredHolder<Fluid, FlowingFluid> SOURCE_PRIMORDIAL = FLUIDS.register(
            "primordial",
            () -> new BaseFlowingFluid.Source(primordialProperties()) {
                @Override
                public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
                    return true;
                }
            }
    );

    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING_PRIMORDIAL = FLUIDS.register(
            "flowing_primordial",
            () -> new BaseFlowingFluid.Flowing(primordialProperties()) {
                @Override
                public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
                    return true;
                }
            }
    );

    private static BaseFlowingFluid.Properties primordialProperties() {
        return new BaseFlowingFluid.Properties(
                PRIMORDIAL_FLUID_TYPE,
                SOURCE_PRIMORDIAL,
                FLOWING_PRIMORDIAL
        )
                .tickRate(60) // 2x slower than Overworld lava (30 ticks)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .block(ModBlocks.FOUNDATION_PRIMORDIAL)
                .bucket(ModItems.PRIMORDIAL_BUCKET);
    }

    public static void register(IEventBus eventBus) {
        FLUID_TYPES.register(eventBus);
        FLUIDS.register(eventBus);
    }
}
