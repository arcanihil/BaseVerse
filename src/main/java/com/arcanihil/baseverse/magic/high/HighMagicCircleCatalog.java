package com.arcanihil.baseverse.magic.high;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Dynamically classifies all survival-obtainable vanilla Minecraft items across
 * the 4 Tiers of High Magic Circles with value-scaled Magical Exhaustion costs.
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

    private static final Set<String> EXCLUDED_IDS = Set.of(
            "air", "barrier", "bedrock", "command_block", "chain_command_block",
            "repeating_command_block", "command_block_minecart", "structure_block",
            "structure_void", "jigsaw", "light", "debug_stick", "knowledge_book",
            "spawner", "trial_spawner", "vault", "reinforced_deepslate",
            "end_portal_frame", "budding_amethyst", "petrified_oak_slab",
            "farmland", "dirt_path", "infested_stone", "infested_cobblestone",
            "infested_stone_bricks", "infested_mossy_stone_bricks",
            "infested_cracked_stone_bricks", "infested_chiseled_stone_bricks",
            "infested_deepslate", "frogspawn", "player_head", "bundle"
    );

    private static List<CircleEntry> cachedEntries;

    private HighMagicCircleCatalog() {
    }

    public static List<CircleEntry> getAllEntries() {
        if (cachedEntries == null) {
            List<CircleEntry> list = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                if (!"minecraft".equals(id.getNamespace()) || item == Items.AIR || item instanceof SpawnEggItem) {
                    continue;
                }
                String path = id.getPath();
                if (EXCLUDED_IDS.contains(path)) {
                    continue;
                }
                list.add(classify(item, path));
            }
            list.sort(Comparator.comparingInt(CircleEntry::minTier)
                    .thenComparing(e -> e.item().getDescriptionId()));
            cachedEntries = List.copyOf(list);
        }
        return cachedEntries;
    }

    private static CircleEntry classify(Item item, String path) {
        ItemStack sample = new ItemStack(item);
        Rarity rarity = sample.getRarity();

        // Tier 4: Epic & Endgame treasures
        if (rarity == Rarity.EPIC || path.contains("netherite") || path.equals("nether_star")
                || path.equals("beacon") || path.equals("dragon_egg")
                || path.equals("totem_of_undying") || path.equals("heart_of_the_sea")
                || path.equals("trident") || path.contains("shulker") || path.equals("conduit")
                || path.equals("dragon_breath") || path.equals("dragon_head")
                || path.equals("wither_skeleton_skull") || path.equals("heavy_core")
                || path.equals("mace") || path.equals("elytra")) {
            float cost = (rarity == Rarity.EPIC || path.equals("nether_star")
                    || path.equals("beacon") || path.equals("dragon_egg")
                    || path.equals("netherite_block")) ? 98.0F : 90.0F;
            return new CircleEntry(4, item, 1, cost);
        }

        // Tier 3: Rare / Uncommon / Precious gems & high-tier artifacts
        if (rarity == Rarity.RARE || rarity == Rarity.UNCOMMON || path.contains("diamond")
                || path.contains("emerald") || path.equals("ancient_debris")
                || path.equals("ghast_tear") || path.equals("ender_eye")
                || path.equals("echo_shard") || path.equals("recovery_compass")
                || path.contains("smithing_template") || path.equals("breeze_rod")
                || path.contains("music_disc") || path.equals("golden_apple")
                || path.equals("enchanted_book") || path.equals("nether_wart")) {
            float cost;
            if (path.equals("diamond_block")) {
                cost = 82.0F;
            } else if (rarity == Rarity.RARE || path.contains("diamond") || path.equals("ancient_debris")) {
                cost = 76.0F;
            } else {
                cost = 64.0F;
            }
            return new CircleEntry(3, item, 1, cost);
        }

        // Tier 2: Metals, redstone, nether/end resources & utility blocks
        if (path.contains("gold") || path.contains("iron") || path.contains("copper")
                || path.contains("redstone") || path.contains("lapis") || path.contains("quartz")
                || path.contains("amethyst") || path.contains("obsidian") || path.contains("ender_pearl")
                || path.contains("blaze") || path.contains("prismarine") || path.contains("slime")
                || path.contains("magma") || path.contains("glowstone") || path.contains("honey")
                || path.contains("phantom") || path.contains("sponge") || path.contains("anvil")
                || path.equals("enchanting_table") || path.equals("brewing_stand")
                || path.equals("hopper") || path.contains("piston") || path.equals("observer")
                || path.equals("comparator") || path.equals("repeater") || path.equals("tnt")
                || path.contains("rail") || path.contains("bucket") || path.contains("compass")
                || path.equals("clock") || path.equals("spyglass") || path.equals("bow")
                || path.equals("crossbow") || path.equals("shield")) {
            return new CircleEntry(2, item, 1, 42.0F);
        }

        // Tier 1: Common vanilla blocks & items
        int count = sample.getMaxStackSize() >= 16 ? 4 : 1;
        return new CircleEntry(1, item, count, 20.0F);
    }

    public static List<CircleEntry> entriesForTier(int tier) {
        return getAllEntries().stream().filter(e -> e.minTier() <= tier).toList();
    }

    public static CircleEntry find(ResourceLocation id, int tier) {
        for (CircleEntry entry : getAllEntries()) {
            if (entry.minTier() <= tier && entry.itemId().equals(id)) {
                return entry;
            }
        }
        return null;
    }
}
