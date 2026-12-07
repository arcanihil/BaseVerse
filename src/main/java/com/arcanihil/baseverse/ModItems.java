package com.arcanihil.baseverse;

import com.arcanihil.baseverse.fluid.ModFluids;
import com.arcanihil.baseverse.path.PathSealItem;
import com.arcanihil.baseverse.stats.TrainingWeightsItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry holder for all BaseVerse items, block items, and buckets.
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
    public static final DeferredItem<BlockItem> MAGIC_TABLE_ITEM = registerBlockItem("magic_table", ModBlocks.MAGIC_TABLE);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_OAK_ITEM = registerBlockItem("magic_table_oak", ModBlocks.MAGIC_TABLE_OAK);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_SPRUCE_ITEM = registerBlockItem("magic_table_spruce", ModBlocks.MAGIC_TABLE_SPRUCE);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_JUNGLE_ITEM = registerBlockItem("magic_table_jungle", ModBlocks.MAGIC_TABLE_JUNGLE);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_ACACIA_ITEM = registerBlockItem("magic_table_acacia", ModBlocks.MAGIC_TABLE_ACACIA);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_DARK_OAK_ITEM = registerBlockItem("magic_table_dark_oak", ModBlocks.MAGIC_TABLE_DARK_OAK);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_MANGROVE_ITEM = registerBlockItem("magic_table_mangrove", ModBlocks.MAGIC_TABLE_MANGROVE);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_CHERRY_ITEM = registerBlockItem("magic_table_cherry", ModBlocks.MAGIC_TABLE_CHERRY);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_BAMBOO_ITEM = registerBlockItem("magic_table_bamboo", ModBlocks.MAGIC_TABLE_BAMBOO);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_CRIMSON_ITEM = registerBlockItem("magic_table_crimson", ModBlocks.MAGIC_TABLE_CRIMSON);
    public static final DeferredItem<BlockItem> MAGIC_TABLE_WARPED_ITEM = registerBlockItem("magic_table_warped", ModBlocks.MAGIC_TABLE_WARPED);

    // 9 Foundation BlockItems / Bucket
    public static final DeferredItem<BlockItem> FOUNDATION_DESTRUCTION_ITEM = registerBlockItem("foundation_destruction", ModBlocks.FOUNDATION_DESTRUCTION);
    public static final DeferredItem<BlockItem> FOUNDATION_IDEAL_ITEM = registerBlockItem("foundation_ideal", ModBlocks.FOUNDATION_IDEAL);
    public static final DeferredItem<BlockItem> FOUNDATION_MAXIMUM_ITEM = registerBlockItem("foundation_maximum", ModBlocks.FOUNDATION_MAXIMUM);
    public static final DeferredItem<BlockItem> FOUNDATION_CREATION_ITEM = registerBlockItem("foundation_creation", ModBlocks.FOUNDATION_CREATION);
    public static final DeferredItem<BlockItem> FOUNDATION_SIN_ITEM = registerBlockItem("foundation_sin", ModBlocks.FOUNDATION_SIN);
    public static final DeferredItem<BlockItem> FOUNDATION_SYMMETRY_ITEM = registerBlockItem("foundation_symmetry", ModBlocks.FOUNDATION_SYMMETRY);
    public static final DeferredItem<BlockItem> FOUNDATION_HOLINESS_ITEM = registerBlockItem("foundation_holiness", ModBlocks.FOUNDATION_HOLINESS);
    public static final DeferredItem<BlockItem> FOUNDATION_NOTHINGNESS_ITEM = registerBlockItem("foundation_nothingness", ModBlocks.FOUNDATION_NOTHINGNESS);
    public static final DeferredItem<Item> PRIMORDIAL_OOZE = ITEMS.register(
            "primordial_ooze",
            () -> new BucketItem(ModFluids.SOURCE_PRIMORDIAL.get(), new Item.Properties().stacksTo(16))
    );
    public static final DeferredItem<Item> PATH_SEAL = ITEMS.register(
            "path_seal",
            () -> new PathSealItem(new Item.Properties().stacksTo(1))
    );

    // 9 School Catalyst Amulets
    public static final DeferredItem<Item> CATALYST_HIGH = registerSingleItem("catalyst_high");
    public static final DeferredItem<Item> CATALYST_ANCIENT = registerSingleItem("catalyst_ancient");
    public static final DeferredItem<Item> CATALYST_ANTIMAGIC = registerSingleItem("catalyst_antimagic");
    public static final DeferredItem<Item> CATALYST_PRAYER = registerSingleItem("catalyst_prayer");
    public static final DeferredItem<Item> CATALYST_CURSED = registerSingleItem("catalyst_cursed");
    public static final DeferredItem<Item> CATALYST_PALACE = registerSingleItem("catalyst_palace");
    public static final DeferredItem<Item> CATALYST_FORBIDDEN = registerSingleItem("catalyst_forbidden");
    public static final DeferredItem<Item> CATALYST_OVERWHELMING = registerSingleItem("catalyst_overwhelming");
    public static final DeferredItem<Item> CATALYST_WORLD = registerSingleItem("catalyst_world");

    // 3 Tiers of Curios Training Weights
    public static final DeferredItem<Item> IRON_WEIGHTS = ITEMS.register(
            "iron_weights",
            () -> new TrainingWeightsItem(new Item.Properties(), 0.15F, 0.08, 0.05)
    );
    public static final DeferredItem<Item> OBSIDIAN_WEIGHTS = ITEMS.register(
            "obsidian_weights",
            () -> new TrainingWeightsItem(new Item.Properties(), 0.30F, 0.14, 0.08)
    );
    public static final DeferredItem<Item> NETHERITE_WEIGHTS = ITEMS.register(
            "netherite_weights",
            () -> new TrainingWeightsItem(new Item.Properties().fireResistant(), 0.50F, 0.20, 0.12)
    );

    private static DeferredItem<Item> registerSimpleItem(String name) {
        return ITEMS.registerSimpleItem(name, new Item.Properties());
    }

    private static DeferredItem<Item> registerSingleItem(String name) {
        return ITEMS.registerSimpleItem(name, new Item.Properties().stacksTo(1));
    }

    private static DeferredItem<BlockItem> registerBlockItem(String name, DeferredBlock<Block> block) {
        return ITEMS.registerSimpleBlockItem(name, block);
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
