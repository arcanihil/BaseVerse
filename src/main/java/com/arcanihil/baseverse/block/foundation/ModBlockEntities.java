package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.magic.MagicTableBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry holder for BaseVerse BlockEntityTypes.
 */
public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BaseVerseMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FoundationDestructionBlockEntity>> FOUNDATION_DESTRUCTION =
            BLOCK_ENTITIES.register("foundation_destruction", () ->
                    BlockEntityType.Builder.of(
                            FoundationDestructionBlockEntity::new,
                            ModBlocks.FOUNDATION_DESTRUCTION.get()
                    ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MagicTableBlockEntity>> MAGIC_TABLE =
            BLOCK_ENTITIES.register("magic_table", () ->
                    BlockEntityType.Builder.of(
                            MagicTableBlockEntity::new,
                            ModBlocks.MAGIC_TABLE.get()
                    ).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
