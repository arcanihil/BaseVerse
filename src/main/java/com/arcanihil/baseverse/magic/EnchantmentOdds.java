package com.arcanihil.baseverse.magic;

/**
 * Computes the probability (0.05..0.95) that an Enchanted Book loses its enchantment
 * during Magic Table concentration, based on Magic Level, enchantment rarity (weight), and level.
 */
public final class EnchantmentOdds {
    private EnchantmentOdds() {
    }

    public static float calculateRandomStripChance(int magicLevel) {
        // Starts at 60% at Lv.1, drops by 3% per Magic level down to 15%
        return Math.max(0.15F, 0.60F - Math.max(0, magicLevel - 1) * 0.03F);
    }

    public static float calculateChosenStripChance(int magicLevel, int weight, int chosenLevel) {
        // Base chance decreases with Magic Level
        float base = Math.max(0.10F, 0.55F - Math.max(0, magicLevel - 1) * 0.025F);

        // Higher rarity (lower weight) increases loss chance; common enchantments reduce it
        float rarityMod;
        if (weight >= 8) {
            rarityMod = -0.12F;
        } else if (weight >= 4) {
            rarityMod = 0.00F;
        } else if (weight >= 2) {
            rarityMod = 0.12F;
        } else {
            rarityMod = 0.22F;
        }

        // Higher enchantment level increases loss chance; level 1 reduces it
        float levelMod = (chosenLevel <= 1) ? -0.08F : (chosenLevel - 1) * 0.08F;

        return Math.max(0.05F, Math.min(0.95F, base + rarityMod + levelMod));
    }
}
