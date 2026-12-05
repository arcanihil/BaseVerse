package com.arcanihil.baseverse;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry holder for all BaseVerse mineral storage blocks.
 */
public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BaseVerseMod.MOD_ID);

    public static final DeferredBlock<Block> RUBY_BLOCK = registerMineralBlock("ruby_block", MapColor.COLOR_RED, false);
    public static final DeferredBlock<Block> MALACHITE_BLOCK = registerMineralBlock("malachite_block", MapColor.COLOR_GREEN, false);
    public static final DeferredBlock<Block> PYRITE_BLOCK = registerMineralBlock("pyrite_block", MapColor.GOLD, false);
    public static final DeferredBlock<Block> AMBER_BLOCK = registerMineralBlock("amber_block", MapColor.COLOR_ORANGE, false);
    public static final DeferredBlock<Block> SAPPHIRE_BLOCK = registerMineralBlock("sapphire_block", MapColor.COLOR_BLUE, false);
    public static final DeferredBlock<Block> IMPERIANITE_BLOCK = registerMineralBlock("imperianite_block", MapColor.COLOR_GRAY, true);

    private static DeferredBlock<Block> registerMineralBlock(String name, MapColor mapColor, boolean nonOccluding) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .mapColor(mapColor)
                .instrument(NoteBlockInstrument.BIT)
                .requiresCorrectToolForDrops()
                .strength(5.0F, 6.0F)
                .sound(SoundType.METAL);
        if (nonOccluding) {
            properties = properties.noOcclusion();
        }
        return BLOCKS.registerSimpleBlock(name, properties);
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
