package com.arcanihil.baseverse.path;

import com.arcanihil.baseverse.client.PathClientHandler;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Item that opens the Three Paths selection screen on right-click.
 */
public class PathSealItem extends Item {
    public PathSealItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (level.isClientSide) {
            PathClientHandler.openPathSelectionScreen();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
