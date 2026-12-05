package com.arcanihil.baseverse.block.foundation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Unbreakable block that opens different workstation GUIs depending on the clicked face:
 * NORTH -> Crafting Table, SOUTH -> Furnace, EAST -> Anvil, WEST -> Smithing Table, UP/DOWN -> Ender Chest.
 */
public class FoundationIdealBlock extends Block {
    private static final Component TITLE_CRAFTING = Component.translatable("container.crafting");
    private static final Component TITLE_FURNACE = Component.translatable("container.furnace");
    private static final Component TITLE_ANVIL = Component.translatable("container.repair");
    private static final Component TITLE_SMITHING = Component.translatable("container.upgrade");
    private static final Component TITLE_ENDER_CHEST = Component.translatable("container.enderchest");

    public FoundationIdealBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Direction face = hit.getDirection();
        ContainerLevelAccess access = ContainerLevelAccess.create(level, pos);

        switch (face) {
            case NORTH -> player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new CraftingMenu(id, inv, access) {
                        @Override
                        public boolean stillValid(Player pl) {
                            return true;
                        }
                    },
                    TITLE_CRAFTING
            ));
            case SOUTH -> player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new FurnaceMenu(id, inv, new SimpleContainer(3), new SimpleContainerData(4)) {
                        @Override
                        public boolean stillValid(Player pl) {
                            return true;
                        }
                    },
                    TITLE_FURNACE
            ));
            case EAST -> player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new AnvilMenu(id, inv, access) {
                        @Override
                        public boolean stillValid(Player pl) {
                            return true;
                        }
                    },
                    TITLE_ANVIL
            ));
            case WEST -> player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new SmithingMenu(id, inv, access) {
                        @Override
                        public boolean stillValid(Player pl) {
                            return true;
                        }
                    },
                    TITLE_SMITHING
            ));
            case UP, DOWN -> player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> ChestMenu.threeRows(id, inv, player.getEnderChestInventory()),
                    TITLE_ENDER_CHEST
            ));
        }
        return InteractionResult.CONSUME;
    }
}
