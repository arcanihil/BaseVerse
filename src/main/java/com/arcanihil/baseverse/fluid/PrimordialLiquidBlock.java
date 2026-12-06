package com.arcanihil.baseverse.fluid;

import com.arcanihil.baseverse.foundation.Foundation;
import com.arcanihil.baseverse.foundation.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * Liquid block for Primordial ("Первичность"): kills any non-creative living entity that touches it
 * and spawns a new Primordial source block at the entity's death position.
 */
public class PrimordialLiquidBlock extends LiquidBlock {
    public PrimordialLiquidBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity living && living.isAlive()) {
            if (living instanceof Player player && (player.isCreative() || player.isSpectator())) {
                super.entityInside(state, level, pos, entity);
                return;
            }
            BlockPos deathPos = living.blockPosition();
            living.hurt(ModDamageTypes.of(level, Foundation.PRIMORDIAL), Float.MAX_VALUE);
            BlockState atDeath = level.getBlockState(deathPos);
            if (atDeath.canBeReplaced() || atDeath.getFluidState().getType() == ModFluids.FLOWING_PRIMORDIAL.get()) {
                level.setBlockAndUpdate(deathPos, defaultBlockState());
            }
        }
        super.entityInside(state, level, pos, entity);
    }
}
