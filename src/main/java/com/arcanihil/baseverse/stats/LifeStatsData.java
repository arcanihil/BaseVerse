package com.arcanihil.baseverse.stats;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Tracks all 4 parts of life: Magical Essence, Soul, Body, and Mind,
 * each with unlock state, level, XP, and exhaustion (0..100%).
 */
public record LifeStatsData(AspectStat magic, AspectStat soul, AspectStat body, AspectStat mind) {
    public record AspectStat(boolean unlocked, int level, int xp, float exhaustion) {
        public static final Codec<AspectStat> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.BOOL.fieldOf("unlocked").forGetter(AspectStat::unlocked),
                Codec.INT.fieldOf("level").forGetter(AspectStat::level),
                Codec.INT.fieldOf("xp").forGetter(AspectStat::xp),
                Codec.FLOAT.fieldOf("exhaustion").forGetter(AspectStat::exhaustion)
        ).apply(inst, AspectStat::new));

        public static final StreamCodec<ByteBuf, AspectStat> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, AspectStat::unlocked,
                ByteBufCodecs.VAR_INT, AspectStat::level,
                ByteBufCodecs.VAR_INT, AspectStat::xp,
                ByteBufCodecs.FLOAT, AspectStat::exhaustion,
                AspectStat::new
        );

        public int requiredXp() {
            return Math.max(100, level * 100);
        }

        public float exhaustionMultiplier() {
            // Higher levels reduce exhaustion gained from actions
            return 1.0F / (1.0F + Math.max(0, level - 1) * 0.15F);
        }

        public AspectStat unlock() {
            return unlocked ? this : new AspectStat(true, 1, 0, exhaustion);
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
            return new AspectStat(true, newLvl, newXp, exhaustion);
        }

        public AspectStat addExhaustion(float baseAmount) {
            float scaled = baseAmount * exhaustionMultiplier();
            float next = Math.max(0.0F, Math.min(100.0F, exhaustion + scaled));
            return new AspectStat(unlocked, level, xp, next);
        }

        public AspectStat recoverExhaustion(float amount) {
            if (exhaustion <= 0.0F) {
                return this;
            }
            float next = Math.max(0.0F, exhaustion - amount);
            return new AspectStat(unlocked, level, xp, next);
        }
    }

    public static final LifeStatsData DEFAULT = new LifeStatsData(
            new AspectStat(false, 0, 0, 0.0F),
            new AspectStat(false, 0, 0, 0.0F),
            new AspectStat(true, 1, 0, 0.0F),
            new AspectStat(true, 1, 0, 0.0F)
    );

    public static final Codec<LifeStatsData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            AspectStat.CODEC.fieldOf("magic").forGetter(LifeStatsData::magic),
            AspectStat.CODEC.fieldOf("soul").forGetter(LifeStatsData::soul),
            AspectStat.CODEC.fieldOf("body").forGetter(LifeStatsData::body),
            AspectStat.CODEC.fieldOf("mind").forGetter(LifeStatsData::mind)
    ).apply(inst, LifeStatsData::new));

    public static final StreamCodec<ByteBuf, LifeStatsData> STREAM_CODEC = StreamCodec.composite(
            AspectStat.STREAM_CODEC, LifeStatsData::magic,
            AspectStat.STREAM_CODEC, LifeStatsData::soul,
            AspectStat.STREAM_CODEC, LifeStatsData::body,
            AspectStat.STREAM_CODEC, LifeStatsData::mind,
            LifeStatsData::new
    );

    public LifeStatsData withMagic(AspectStat magic) {
        return new LifeStatsData(magic, soul, body, mind);
    }

    public LifeStatsData withSoul(AspectStat soul) {
        return new LifeStatsData(magic, soul, body, mind);
    }

    public LifeStatsData withBody(AspectStat body) {
        return new LifeStatsData(magic, soul, body, mind);
    }

    public LifeStatsData withMind(AspectStat mind) {
        return new LifeStatsData(magic, soul, body, mind);
    }
}
