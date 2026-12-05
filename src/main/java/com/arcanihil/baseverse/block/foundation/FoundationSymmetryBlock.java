package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.network.SymmetryPayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Unbreakable block that opens the Symmetry GameRules editor GUI on right-click.
 */
public class FoundationSymmetryBlock extends Block {
    public FoundationSymmetryBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && level.getServer() != null) {
            var rules = SymmetryPayloads.collectRules(level.getServer().getGameRules());
            PacketDistributor.sendToPlayer(serverPlayer, new SymmetryPayloads.OpenSymmetryScreenPayload(rules));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
