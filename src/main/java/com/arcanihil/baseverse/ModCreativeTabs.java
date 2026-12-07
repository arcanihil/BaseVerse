package com.arcanihil.baseverse;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry holder for BaseVerse creative mode tabs.
 */
public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BaseVerseMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BASEVERSE_TAB =
            CREATIVE_MODE_TABS.register("baseverse_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.baseverse"))
                    .icon(() -> ModItems.RUBY.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        // Row 1: 9 core Foundation materials
                        output.accept(ModItems.RUBY.get());
                        output.accept(Items.EMERALD);
                        output.accept(ModItems.MALACHITE.get());
                        output.accept(Items.DIAMOND);
                        output.accept(ModItems.OBSIDIAN_SHARD.get());
                        output.accept(ModItems.PYRITE.get());
                        output.accept(ModItems.AMBER.get());
                        output.accept(ModItems.SAPPHIRE.get());
                        output.accept(Items.AMETHYST_SHARD);

                        // Row 2: 9 corresponding mineral blocks
                        output.accept(ModItems.RUBY_BLOCK_ITEM.get());
                        output.accept(Items.EMERALD_BLOCK);
                        output.accept(ModItems.MALACHITE_BLOCK_ITEM.get());
                        output.accept(Items.DIAMOND_BLOCK);
                        output.accept(Items.OBSIDIAN);
                        output.accept(ModItems.PYRITE_BLOCK_ITEM.get());
                        output.accept(ModItems.AMBER_BLOCK_ITEM.get());
                        output.accept(ModItems.SAPPHIRE_BLOCK_ITEM.get());
                        output.accept(Items.AMETHYST_BLOCK);

                        // Row 3: 9 Foundation blocks (including Primordial bucket)
                        output.accept(ModItems.FOUNDATION_DESTRUCTION_ITEM.get());
                        output.accept(ModItems.FOUNDATION_IDEAL_ITEM.get());
                        output.accept(ModItems.FOUNDATION_MAXIMUM_ITEM.get());
                        output.accept(ModItems.FOUNDATION_CREATION_ITEM.get());
                        output.accept(ModItems.FOUNDATION_SIN_ITEM.get());
                        output.accept(ModItems.FOUNDATION_SYMMETRY_ITEM.get());
                        output.accept(ModItems.FOUNDATION_HOLINESS_ITEM.get());
                        output.accept(ModItems.FOUNDATION_NOTHINGNESS_ITEM.get());
                        output.accept(ModItems.PRIMORDIAL_OOZE.get());

                        // Row 4: 9 School Catalyst Amulets (right after the 9 Foundations)
                        output.accept(ModItems.CATALYST_ANTIMAGIC.get());
                        output.accept(ModItems.CATALYST_PALACE.get());
                        output.accept(ModItems.CATALYST_OVERWHELMING.get());
                        output.accept(ModItems.CATALYST_HIGH.get());
                        output.accept(ModItems.CATALYST_CURSED.get());
                        output.accept(ModItems.CATALYST_WORLD.get());
                        output.accept(ModItems.CATALYST_PRAYER.get());
                        output.accept(ModItems.CATALYST_FORBIDDEN.get());
                        output.accept(ModItems.CATALYST_ANCIENT.get());

                        // Row 5: Ores, Imperianite & Path Seal
                        output.accept(ModItems.RUBY_ORE_ITEM.get());
                        output.accept(ModItems.DEEPSLATE_RUBY_ORE_ITEM.get());
                        output.accept(ModItems.AMBER_ORE_ITEM.get());
                        output.accept(ModItems.SAPPHIRE_ORE_ITEM.get());
                        output.accept(ModItems.DEEPSLATE_SAPPHIRE_ORE_ITEM.get());
                        output.accept(ModItems.IMPERIANITE.get());
                        output.accept(ModItems.IMPERIANITE_BLOCK_ITEM.get());
                        output.accept(ModItems.PATH_SEAL.get());

                        // Row 6+: All 11 Wood Tables together
                        output.accept(ModItems.MAGIC_TABLE_OAK_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_SPRUCE_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_JUNGLE_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_ACACIA_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_DARK_OAK_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_MANGROVE_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_CHERRY_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_BAMBOO_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_CRIMSON_ITEM.get());
                        output.accept(ModItems.MAGIC_TABLE_WARPED_ITEM.get());

                        // Curios Training Weights
                        output.accept(ModItems.IRON_WEIGHTS.get());
                        output.accept(ModItems.OBSIDIAN_WEIGHTS.get());
                        output.accept(ModItems.NETHERITE_WEIGHTS.get());
                    })
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
