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
                        // Row 1: 9 core Foundation materials (in order)
                        output.accept(ModItems.RUBY.get());
                        output.accept(Items.EMERALD);
                        output.accept(ModItems.MALACHITE.get());
                        output.accept(Items.DIAMOND);
                        output.accept(ModItems.OBSIDIAN_SHARD.get());
                        output.accept(ModItems.PYRITE.get());
                        output.accept(ModItems.AMBER.get());
                        output.accept(ModItems.SAPPHIRE.get());
                        output.accept(Items.AMETHYST_SHARD);

                        // Row 2: 9 corresponding blocks aligned directly underneath
                        output.accept(ModItems.RUBY_BLOCK_ITEM.get());
                        output.accept(Items.EMERALD_BLOCK);
                        output.accept(ModItems.MALACHITE_BLOCK_ITEM.get());
                        output.accept(Items.DIAMOND_BLOCK);
                        output.accept(Items.OBSIDIAN);
                        output.accept(ModItems.PYRITE_BLOCK_ITEM.get());
                        output.accept(ModItems.AMBER_BLOCK_ITEM.get());
                        output.accept(ModItems.SAPPHIRE_BLOCK_ITEM.get());
                        output.accept(Items.AMETHYST_BLOCK);

                        // Row 3: Ores, followed by Imperianite at the end
                        output.accept(ModItems.RUBY_ORE_ITEM.get());
                        output.accept(ModItems.DEEPSLATE_RUBY_ORE_ITEM.get());
                        output.accept(ModItems.AMBER_ORE_ITEM.get());
                        output.accept(ModItems.SAPPHIRE_ORE_ITEM.get());
                        output.accept(ModItems.DEEPSLATE_SAPPHIRE_ORE_ITEM.get());
                        output.accept(ModItems.IMPERIANITE.get());
                        output.accept(ModItems.IMPERIANITE_BLOCK_ITEM.get());
                    })
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
