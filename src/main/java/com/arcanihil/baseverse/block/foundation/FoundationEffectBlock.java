package com.arcanihil.baseverse.block.foundation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Applies all non-instant status effects of a given category (HARMFUL or BENEFICIAL)
 * to any living entity standing on top of this block.
 */
public class FoundationEffectBlock extends Block {
    private final MobEffectCategory targetCategory;

    public FoundationEffectBlock(Properties properties, MobEffectCategory targetCategory) {
        super(properties);
        this.targetCategory = targetCategory;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity living) {
            for (Holder.Reference<MobEffect> holder : BuiltInRegistries.MOB_EFFECT.holders().toList()) {
                MobEffect effect = holder.value();
                if (effect.getCategory() == targetCategory && !effect.isInstantenous()) {
                    living.addEffect(new MobEffectInstance(holder, 100, 0, true, true));
                }
            }
        }
        super.stepOn(level, pos, state, entity);
    }
}
