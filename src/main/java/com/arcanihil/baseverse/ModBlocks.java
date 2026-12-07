package com.arcanihil.baseverse;

import com.arcanihil.baseverse.block.foundation.FoundationCreationBlock;
import com.arcanihil.baseverse.block.foundation.FoundationDestructionBlock;
import com.arcanihil.baseverse.block.foundation.FoundationEffectBlock;
import com.arcanihil.baseverse.block.foundation.FoundationIdealBlock;
import com.arcanihil.baseverse.block.foundation.FoundationMaximumBlock;
import com.arcanihil.baseverse.block.foundation.FoundationNothingnessBlock;
import com.arcanihil.baseverse.block.foundation.FoundationSymmetryBlock;
import com.arcanihil.baseverse.fluid.ModFluids;
import com.arcanihil.baseverse.fluid.PrimordialLiquidBlock;
import com.arcanihil.baseverse.magic.MagicTableBlock;
import com.arcanihil.baseverse.magic.high.HighMagicCircleBlock;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry holder for all BaseVerse mineral blocks, ores, and Foundation blocks.
 */
public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BaseVerseMod.MOD_ID);

    // Storage blocks
    public static final DeferredBlock<Block> RUBY_BLOCK = registerMineralBlock("ruby_block", MapColor.COLOR_RED);
    public static final DeferredBlock<Block> MALACHITE_BLOCK = registerMineralBlock("malachite_block", MapColor.COLOR_GREEN);
    public static final DeferredBlock<Block> PYRITE_BLOCK = registerMineralBlock("pyrite_block", MapColor.GOLD);
    public static final DeferredBlock<Block> AMBER_BLOCK = registerMineralBlock("amber_block", MapColor.COLOR_ORANGE);
    public static final DeferredBlock<Block> SAPPHIRE_BLOCK = registerMineralBlock("sapphire_block", MapColor.COLOR_BLUE);

    public static final DeferredBlock<Block> IMPERIANITE_BLOCK = BLOCKS.register(
            "imperianite_block",
            () -> new ImperianiteBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .instrument(NoteBlockInstrument.BIT)
                    .strength(-1.0F, 3600000.0F)
                    .noOcclusion()
                    .isValidSpawn(Blocks::never)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .sound(SoundType.METAL))
    );

    // Ores
    public static final DeferredBlock<Block> AMBER_ORE = registerOreBlock("amber_ore", false);
    public static final DeferredBlock<Block> RUBY_ORE = registerOreBlock("ruby_ore", false);
    public static final DeferredBlock<Block> DEEPSLATE_RUBY_ORE = registerOreBlock("deepslate_ruby_ore", true);
    public static final DeferredBlock<Block> SAPPHIRE_ORE = registerOreBlock("sapphire_ore", false);
    public static final DeferredBlock<Block> DEEPSLATE_SAPPHIRE_ORE = registerOreBlock("deepslate_sapphire_ore", true);

    // Magic Path blocks (all 11 vanilla wood types; birch keeps "magic_table" id)
    public static final DeferredBlock<Block> MAGIC_TABLE = registerMagicTable("magic_table", MapColor.SAND, SoundType.WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_OAK = registerMagicTable("magic_table_oak", MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_SPRUCE = registerMagicTable("magic_table_spruce", MapColor.PODZOL, SoundType.WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_JUNGLE = registerMagicTable("magic_table_jungle", MapColor.DIRT, SoundType.WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_ACACIA = registerMagicTable("magic_table_acacia", MapColor.COLOR_ORANGE, SoundType.WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_DARK_OAK = registerMagicTable("magic_table_dark_oak", MapColor.COLOR_BROWN, SoundType.WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_MANGROVE = registerMagicTable("magic_table_mangrove", MapColor.COLOR_RED, SoundType.WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_CHERRY = registerMagicTable("magic_table_cherry", MapColor.TERRACOTTA_WHITE, SoundType.CHERRY_WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_BAMBOO = registerMagicTable("magic_table_bamboo", MapColor.COLOR_YELLOW, SoundType.BAMBOO_WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_CRIMSON = registerMagicTable("magic_table_crimson", MapColor.CRIMSON_STEM, SoundType.NETHER_WOOD);
    public static final DeferredBlock<Block> MAGIC_TABLE_WARPED = registerMagicTable("magic_table_warped", MapColor.WARPED_STEM, SoundType.NETHER_WOOD);

    public static final DeferredBlock<Block> HIGH_MAGIC_CIRCLE = BLOCKS.register(
            "high_magic_circle",
            () -> new HighMagicCircleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .instabreak()
                    .noCollission()
                    .noOcclusion()
                    .lightLevel(state -> 12)
                    .sound(SoundType.AMETHYST))
    );

    private static DeferredBlock<Block> registerMagicTable(String name, MapColor color, SoundType sound) {
        return BLOCKS.register(name, () -> new MagicTableBlock(BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASS)
                .strength(2.5F)
                .noOcclusion()
                .sound(sound)));
    }

    // 9 Foundation blocks
    public static final DeferredBlock<Block> FOUNDATION_DESTRUCTION = BLOCKS.register(
            "foundation_destruction",
            () -> new FoundationDestructionBlock(unbreakableProps(MapColor.COLOR_RED)
                    .lightLevel(state -> 15)
                    .sound(SoundType.AMETHYST))
    );
    public static final DeferredBlock<Block> FOUNDATION_IDEAL = BLOCKS.register(
            "foundation_ideal",
            () -> new FoundationIdealBlock(unbreakableProps(MapColor.EMERALD).sound(SoundType.METAL))
    );
    public static final DeferredBlock<Block> FOUNDATION_MAXIMUM = BLOCKS.register(
            "foundation_maximum",
            () -> new FoundationMaximumBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(-1.0F, Float.MAX_VALUE)
                    .isValidSpawn(Blocks::never)
                    .sound(SoundType.NETHERITE_BLOCK))
    );
    public static final DeferredBlock<Block> FOUNDATION_CREATION = BLOCKS.register(
            "foundation_creation",
            () -> new FoundationCreationBlock(unbreakableProps(MapColor.SNOW)
                    .lightLevel(state -> 10)
                    .sound(SoundType.AMETHYST))
    );
    public static final DeferredBlock<Block> FOUNDATION_SIN = BLOCKS.register(
            "foundation_sin",
            () -> new FoundationEffectBlock(unbreakableProps(MapColor.COLOR_BLACK)
                    .sound(SoundType.DEEPSLATE), MobEffectCategory.HARMFUL)
    );
    public static final DeferredBlock<Block> FOUNDATION_SYMMETRY = BLOCKS.register(
            "foundation_symmetry",
            () -> new FoundationSymmetryBlock(unbreakableProps(MapColor.COLOR_PURPLE).sound(SoundType.AMETHYST))
    );
    public static final DeferredBlock<Block> FOUNDATION_HOLINESS = BLOCKS.register(
            "foundation_holiness",
            () -> new FoundationEffectBlock(unbreakableProps(MapColor.GOLD)
                    .lightLevel(state -> 12)
                    .sound(SoundType.AMETHYST), MobEffectCategory.BENEFICIAL)
    );
    public static final DeferredBlock<Block> FOUNDATION_NOTHINGNESS = BLOCKS.register(
            "foundation_nothingness",
            () -> new FoundationNothingnessBlock(unbreakableProps(MapColor.COLOR_CYAN)
                    .noCollission()
                    .noOcclusion()
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .sound(SoundType.GLASS))
    );
    public static final DeferredBlock<LiquidBlock> FOUNDATION_PRIMORDIAL = BLOCKS.register(
            "foundation_primordial",
            () -> new PrimordialLiquidBlock(ModFluids.SOURCE_PRIMORDIAL.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .replaceable()
                    .noCollission()
                    .strength(100.0F)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable()
                    .liquid()
                    .lightLevel(state -> 8)
                    .sound(SoundType.EMPTY))
    );

    private static BlockBehaviour.Properties unbreakableProps(MapColor mapColor) {
        return BlockBehaviour.Properties.of()
                .mapColor(mapColor)
                .strength(-1.0F, 3600000.0F)
                .isValidSpawn(Blocks::never);
    }

    private static DeferredBlock<Block> registerMineralBlock(String name, MapColor mapColor) {
        return BLOCKS.registerSimpleBlock(name, BlockBehaviour.Properties.of()
                .mapColor(mapColor)
                .instrument(NoteBlockInstrument.BIT)
                .requiresCorrectToolForDrops()
                .strength(5.0F, 6.0F)
                .sound(SoundType.METAL));
    }

    private static DeferredBlock<Block> registerOreBlock(String name, boolean deepslate) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .mapColor(deepslate ? MapColor.DEEPSLATE : MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(deepslate ? 4.5F : 3.0F, 3.0F)
                .sound(deepslate ? SoundType.DEEPSLATE : SoundType.STONE);
        return BLOCKS.register(name, () -> new DropExperienceBlock(UniformInt.of(3, 7), props));
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
