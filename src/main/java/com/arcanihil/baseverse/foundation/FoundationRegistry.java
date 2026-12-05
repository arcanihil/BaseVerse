package com.arcanihil.baseverse.foundation;

import com.arcanihil.baseverse.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Maps BaseVerse and vanilla core materials to their intrinsic Foundation attribute.
 */
public class FoundationRegistry {
    private static Map<Item, Foundation> defaults;

    private static Map<Item, Foundation> getDefaults() {
        if (defaults == null) {
            defaults = Map.ofEntries(
                    Map.entry(ModItems.RUBY.get(), Foundation.DESTRUCTION),
                    Map.entry(ModItems.RUBY_BLOCK_ITEM.get(), Foundation.DESTRUCTION),

                    Map.entry(Items.EMERALD, Foundation.IDEAL),
                    Map.entry(Items.EMERALD_BLOCK, Foundation.IDEAL),

                    Map.entry(ModItems.MALACHITE.get(), Foundation.MAXIMUM),
                    Map.entry(ModItems.MALACHITE_BLOCK_ITEM.get(), Foundation.MAXIMUM),

                    Map.entry(Items.DIAMOND, Foundation.CREATION),
                    Map.entry(Items.DIAMOND_BLOCK, Foundation.CREATION),

                    Map.entry(ModItems.OBSIDIAN_SHARD.get(), Foundation.SIN),
                    Map.entry(Items.OBSIDIAN, Foundation.SIN),

                    Map.entry(ModItems.PYRITE.get(), Foundation.SYMMETRY),
                    Map.entry(ModItems.PYRITE_BLOCK_ITEM.get(), Foundation.SYMMETRY),

                    Map.entry(ModItems.AMBER.get(), Foundation.HOLINESS),
                    Map.entry(ModItems.AMBER_BLOCK_ITEM.get(), Foundation.HOLINESS),

                    Map.entry(ModItems.SAPPHIRE.get(), Foundation.NOTHINGNESS),
                    Map.entry(ModItems.SAPPHIRE_BLOCK_ITEM.get(), Foundation.NOTHINGNESS),

                    Map.entry(Items.AMETHYST_SHARD, Foundation.PRIMORDIAL),
                    Map.entry(Items.AMETHYST_BLOCK, Foundation.PRIMORDIAL)
            );
        }
        return defaults;
    }

    @Nullable
    public static Foundation get(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Foundation component = stack.get(ModDataComponents.FOUNDATION.get());
        if (component != null) {
            return component;
        }
        return getDefaults().get(stack.getItem());
    }
}
