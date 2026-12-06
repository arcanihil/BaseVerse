package com.arcanihil.baseverse.stats;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Tracks all 4 parts of life: Magical Essence, Soul, Body, and Mind,
 * along with unspent skill points (earned every 5th level) and unlocked perks/abilities.
 */
public record LifeStatsData(
        AspectStat magic,
        AspectStat soul,
        AspectStat body,
        AspectStat mind,
        int skillPoints,
        BodyPerks bodyPerks
) {
    public record AspectStat(boolean unlocked, int level, int xp, float exhaustion, boolean exhausted) {
        public static final Codec<AspectStat> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.BOOL.fieldOf("unlocked").forGetter(AspectStat::unlocked),
                Codec.INT.fieldOf("level").forGetter(AspectStat::level),
                Codec.INT.fieldOf("xp").forGetter(AspectStat::xp),
                Codec.FLOAT.fieldOf("exhaustion").forGetter(AspectStat::exhaustion),
                Codec.BOOL.optionalFieldOf("exhausted", false).forGetter(AspectStat::exhausted)
        ).apply(inst, AspectStat::new));

        public static final StreamCodec<ByteBuf, AspectStat> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, AspectStat::unlocked,
                ByteBufCodecs.VAR_INT, AspectStat::level,
                ByteBufCodecs.VAR_INT, AspectStat::xp,
                ByteBufCodecs.FLOAT, AspectStat::exhaustion,
                ByteBufCodecs.BOOL, AspectStat::exhausted,
                AspectStat::new
        );

        public int requiredXp() {
            return Math.max(100, level * 100);
        }

        public float exhaustionMultiplier() {
            return 1.0F / (1.0F + Math.max(0, level - 1) * 0.15F);
        }

        public int calculateEarlyMethodXp(int baseXp) {
            if (!unlocked) {
                return 0;
            }
            float diminishing = 1.0F / (1.0F + Math.max(0, level - 1) * 0.55F);
            return Math.max(1, Math.round(baseXp * diminishing));
        }

        public AspectStat unlock() {
            return unlocked ? this : new AspectStat(true, 1, 0, exhaustion, exhausted);
        }

        public AspectStat addXp(int amount) {
            if (!unlocked) {
                return unlock();
            }
            int newXp = xp + amount;
            int newLvl = level;
            while (newXp >= Math.max(100, newLvl * 100)) {
                newXp -= Math.max(100, newLvl * 100);
                newLvl++;
            }
            return new AspectStat(true, newLvl, newXp, exhaustion, exhausted);
        }

        public AspectStat addEarlyMethodXp(int baseXp) {
            return addXp(calculateEarlyMethodXp(baseXp));
        }

        public AspectStat addExhaustion(float baseAmount) {
            float scaled = baseAmount * exhaustionMultiplier();
            float next = Math.max(0.0F, Math.min(100.0F, exhaustion + scaled));
            boolean nextExhausted = exhausted || next >= 100.0F;
            return new AspectStat(unlocked, level, xp, next, nextExhausted);
        }

        public AspectStat recoverExhaustion(float amount) {
            if (exhaustion <= 0.0F && !exhausted) {
                return this;
            }
            float next = Math.max(0.0F, exhaustion - amount);
            boolean nextExhausted = exhausted && next > 0.0F;
            return new AspectStat(unlocked, level, xp, next, nextExhausted);
        }
    }

    public record BodyPerks(int staminaRank, int strengthRank, int healthRank, int miningRank, boolean dashUnlocked) {
        public static final BodyPerks DEFAULT = new BodyPerks(0, 0, 0, 0, false);

        public static final Codec<BodyPerks> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.INT.optionalFieldOf("staminaRank", 0).forGetter(BodyPerks::staminaRank),
                Codec.INT.optionalFieldOf("strengthRank", 0).forGetter(BodyPerks::strengthRank),
                Codec.INT.optionalFieldOf("healthRank", 0).forGetter(BodyPerks::healthRank),
                Codec.INT.optionalFieldOf("miningRank", 0).forGetter(BodyPerks::miningRank),
                Codec.BOOL.optionalFieldOf("dashUnlocked", false).forGetter(BodyPerks::dashUnlocked)
        ).apply(inst, BodyPerks::new));

        public static final StreamCodec<ByteBuf, BodyPerks> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BodyPerks::staminaRank,
                ByteBufCodecs.VAR_INT, BodyPerks::strengthRank,
                ByteBufCodecs.VAR_INT, BodyPerks::healthRank,
                ByteBufCodecs.VAR_INT, BodyPerks::miningRank,
                ByteBufCodecs.BOOL, BodyPerks::dashUnlocked,
                BodyPerks::new
        );

        public float staminaCostFactor() {
            return Math.max(0.40F, 1.0F - staminaRank * 0.15F);
        }

        public float recoveryFactor() {
            return 1.0F + staminaRank * 0.25F;
        }
    }

    public static final LifeStatsData DEFAULT = new LifeStatsData(
            new AspectStat(false, 0, 0, 0.0F, false),
            new AspectStat(false, 0, 0, 0.0F, false),
            new AspectStat(true, 1, 0, 0.0F, false),
            new AspectStat(true, 1, 0, 0.0F, false),
            0,
            BodyPerks.DEFAULT
    );

    public static final Codec<LifeStatsData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            AspectStat.CODEC.fieldOf("magic").forGetter(LifeStatsData::magic),
            AspectStat.CODEC.fieldOf("soul").forGetter(LifeStatsData::soul),
            AspectStat.CODEC.fieldOf("body").forGetter(LifeStatsData::body),
            AspectStat.CODEC.fieldOf("mind").forGetter(LifeStatsData::mind),
            Codec.INT.optionalFieldOf("skillPoints", 0).forGetter(LifeStatsData::skillPoints),
            BodyPerks.CODEC.optionalFieldOf("bodyPerks", BodyPerks.DEFAULT).forGetter(LifeStatsData::bodyPerks)
    ).apply(inst, LifeStatsData::new));

    public static final StreamCodec<ByteBuf, LifeStatsData> STREAM_CODEC = StreamCodec.composite(
            AspectStat.STREAM_CODEC, LifeStatsData::magic,
            AspectStat.STREAM_CODEC, LifeStatsData::soul,
            AspectStat.STREAM_CODEC, LifeStatsData::body,
            AspectStat.STREAM_CODEC, LifeStatsData::mind,
            ByteBufCodecs.VAR_INT, LifeStatsData::skillPoints,
            BodyPerks.STREAM_CODEC, LifeStatsData::bodyPerks,
            LifeStatsData::new
    );

    public static int earnedPointsBetween(int oldLevel, int newLevel) {
        if (newLevel <= oldLevel) {
            return 0;
        }
        return (newLevel / 5) - (oldLevel / 5);
    }

    public LifeStatsData withMagic(AspectStat nextMagic) {
        int bonus = earnedPointsBetween(magic.level(), nextMagic.level());
        return new LifeStatsData(nextMagic, soul, body, mind, skillPoints + bonus, bodyPerks);
    }

    public LifeStatsData withSoul(AspectStat nextSoul) {
        int bonus = earnedPointsBetween(soul.level(), nextSoul.level());
        return new LifeStatsData(magic, nextSoul, body, mind, skillPoints + bonus, bodyPerks);
    }

    public LifeStatsData withBody(AspectStat nextBody) {
        int bonus = earnedPointsBetween(body.level(), nextBody.level());
        return new LifeStatsData(magic, soul, nextBody, mind, skillPoints + bonus, bodyPerks);
    }

    public LifeStatsData withMind(AspectStat nextMind) {
        int bonus = earnedPointsBetween(mind.level(), nextMind.level());
        return new LifeStatsData(magic, soul, body, nextMind, skillPoints + bonus, bodyPerks);
    }

    public LifeStatsData withPerkPurchase(int cost, BodyPerks nextPerks) {
        return new LifeStatsData(magic, soul, body, mind, Math.max(0, skillPoints - cost), nextPerks);
    }
}
