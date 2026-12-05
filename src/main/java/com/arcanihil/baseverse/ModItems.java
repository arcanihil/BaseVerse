package com.arcanihil.baseverse;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry holder for all BaseVerse mineral items and block items.
 */
public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BaseVerseMod.MOD_ID);

    public static final DeferredItem<Item> RUBY = registerSimpleItem("ruby");
    public static final DeferredItem<Item> MALACHITE = registerSimpleItem("malachite");
    public static final DeferredItem<Item> PYRITE = registerSimpleItem("pyrite");
    public static final DeferredItem<Item> AMBER = registerSimpleItem("amber");
    public static final DeferredItem<Item> SAPPHIRE = registerSimpleItem("sapphire");
    public static final DeferredItem<Item> OBSIDIAN_SHARD = registerSimpleItem("obsidian_shard");
    public static final DeferredItem<Item> IMPERIANITE = registerSimpleItem("imperianite");

    public static final DeferredItem<BlockItem> RUBY_BLOCK_ITEM = registerBlockItem("ruby_block", ModBlocks.RUBY_BLOCK);
    public static final DeferredItem<BlockItem> MALACHITE_BLOCK_ITEM = registerBlockItem("malachite_block", ModBlocks.MALACHITE_BLOCK);
    public static final DeferredItem<BlockItem> PYRITE_BLOCK_ITEM = registerBlockItem("pyrite_block", ModBlocks.PYRITE_BLOCK);
    public static final DeferredItem<BlockItem> AMBER_BLOCK_ITEM = registerBlockItem("amber_block", ModBlocks.AMBER_BLOCK);
    public static final DeferredItem<BlockItem> SAPPHIRE_BLOCK_ITEM = registerBlockItem("sapphire_block", ModBlocks.SAPPHIRE_BLOCK);
    public static final DeferredItem<BlockItem> IMPERIANITE_BLOCK_ITEM = registerBlockItem("imperianite_block", ModBlocks.IMPERIANITE_BLOCK);

    public static final DeferredItem<BlockItem> AMBER_ORE_ITEM = registerBlockItem("amber_ore", ModBlocks.AMBER_ORE);
    public static final DeferredItem<BlockItem> RUBY_ORE_ITEM = registerBlockItem("ruby_ore", ModBlocks.RUBY_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_RUBY_ORE_ITEM = registerBlockItem("deepslate_ruby_ore", ModBlocks.DEEPSLATE_RUBY_ORE);
    public static final DeferredItem<BlockItem> SAPPHIRE_ORE_ITEM = registerBlockItem("sapphire_ore", ModBlocks.SAPPHIRE_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_SAPPHIRE_ORE_ITEM = registerBlockItem("deepslate_sapphire_ore", ModBlocks.DEEPSLATE_SAPPHIRE_ORE);

    private static DeferredItem<Item> registerSimpleItem(String name) {
        return ITEMS.registerSimpleItem(name, new Item.Properties());
    }

    private static DeferredItem<BlockItem> registerBlockItem(String name, DeferredBlock<Block> block) {
        return ITEMS.registerSimpleBlockItem(name, block);
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
