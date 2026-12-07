package com.arcanihil.baseverse.magic.high;

import com.arcanihil.baseverse.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Defines items conjurable by the 4 Tiers of High Magic Circles and their Magical Exhaustion costs.
 */
public final class HighMagicCircleCatalog {
    public record CircleEntry(int minTier, Item item, int count, float exhaustionCost) {
        public ItemStack createStack() {
            return new ItemStack(item, count);
        }

        public ResourceLocation itemId() {
            return BuiltInRegistries.ITEM.getKey(item);
        }
    }

    public static final List<CircleEntry> ENTRIES = List.of(
            // Tier 1 (Low — 3x3, 2 rings)
            new CircleEntry(1, Items.COBBLESTONE, 16, 18.0F),
            new CircleEntry(1, Items.OAK_LOG, 16, 20.0F),
            new CircleEntry(1, Items.GLASS, 16, 20.0F),
            new CircleEntry(1, Items.COAL, 8, 22.0F),
            new CircleEntry(1, Items.QUARTZ, 8, 25.0F),
            new CircleEntry(1, Items.LEATHER, 4, 26.0F),
            new CircleEntry(1, Items.IRON_INGOT, 4, 32.0F),

            // Tier 2 (Scholar — 5x5, 4 rings)
            new CircleEntry(2, Items.COPPER_INGOT, 8, 38.0F),
            new CircleEntry(2, Items.REDSTONE, 16, 42.0F),
            new CircleEntry(2, Items.LAPIS_LAZULI, 12, 42.0F),
            new CircleEntry(2, Items.GOLD_INGOT, 4, 48.0F),
            new CircleEntry(2, Items.AMETHYST_SHARD, 8, 48.0F),
            new CircleEntry(2, Items.OBSIDIAN, 2, 52.0F),
            new CircleEntry(2, Items.ENDER_PEARL, 1, 56.0F),
            new CircleEntry(2, Items.BLAZE_ROD, 1, 58.0F),

            // Tier 3 (Core — 7x7, 6 rings)
            new CircleEntry(3, Items.EMERALD, 2, 66.0F),
            new CircleEntry(3, Items.DIAMOND, 1, 74.0F),
            new CircleEntry(3, ModItems.RUBY.get(), 1, 76.0F),
            new CircleEntry(3, ModItems.SAPPHIRE.get(), 1, 76.0F),
            new CircleEntry(3, ModItems.AMBER.get(), 1, 76.0F),
            new CircleEntry(3, ModItems.MALACHITE.get(), 1, 78.0F),
            new CircleEntry(3, ModItems.PYRITE.get(), 1, 78.0F),
            new CircleEntry(3, Items.GHAST_TEAR, 1, 82.0F),

            // Tier 4 (Extreme — 9x9, 8 rings)
            new CircleEntry(4, Items.NETHERITE_SCRAP, 1, 90.0F),
            new CircleEntry(4, Items.HEART_OF_THE_SEA, 1, 92.0F),
            new CircleEntry(4, Items.TOTEM_OF_UNDYING, 1, 96.0F),
            new CircleEntry(4, Items.ENCHANTED_GOLDEN_APPLE, 1, 98.0F),
            new CircleEntry(4, Items.NETHER_STAR, 1, 100.0F),
            new CircleEntry(4, Items.ELYTRA, 1, 100.0F)
    );

    private HighMagicCircleCatalog() {
    }

    public static List<CircleEntry> entriesForTier(int tier) {
        return ENTRIES.stream().filter(e -> e.minTier() <= tier).toList();
    }

    public static CircleEntry find(ResourceLocation id, int tier) {
        for (CircleEntry entry : ENTRIES) {
            if (entry.minTier() <= tier && entry.itemId().equals(id)) {
                return entry;
            }
        }
        return null;
    }
}
