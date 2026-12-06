package com.arcanihil.baseverse.stats;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Tracks all 4 parts of life (Magical Essence, Soul, Body, Mind),
 * unspent skill points (earned every 5th level), and skill tree nodes for each aspect.
 */
public record LifeStatsData(
        AspectStat magic,
        AspectStat soul,
        AspectStat body,
        AspectStat mind,
        int skillPoints,
        SkillTreeData tree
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

        public AspectStat addExhaustion(float baseAmount, float maxLimit) {
            float scaled = baseAmount * exhaustionMultiplier();
            float next = Math.max(0.0F, Math.min(maxLimit, exhaustion + scaled));
            boolean nextExhausted = exhausted || next >= maxLimit;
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

    public record SkillTreeData(
            boolean magicLimit,
            boolean magicMindful,
            boolean soulLimit,
            boolean bodyLimit,
            boolean mindLimit,
            int bodySprint,
            int bodyJump,
            int bodyMining,
            int bodyCombat,
            int bodyHealth,
            boolean bodyDash
    ) {
        public static final SkillTreeData DEFAULT = new SkillTreeData(
                false, false, false, false, false,
                0, 0, 0, 0, 0, false
        );

        public static final Codec<SkillTreeData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.BOOL.optionalFieldOf("magicLimit", false).forGetter(SkillTreeData::magicLimit),
                Codec.BOOL.optionalFieldOf("magicMindful", false).forGetter(SkillTreeData::magicMindful),
                Codec.BOOL.optionalFieldOf("soulLimit", false).forGetter(SkillTreeData::soulLimit),
                Codec.BOOL.optionalFieldOf("bodyLimit", false).forGetter(SkillTreeData::bodyLimit),
                Codec.BOOL.optionalFieldOf("mindLimit", false).forGetter(SkillTreeData::mindLimit),
                Codec.INT.optionalFieldOf("bodySprint", 0).forGetter(SkillTreeData::bodySprint),
                Codec.INT.optionalFieldOf("bodyJump", 0).forGetter(SkillTreeData::bodyJump),
                Codec.INT.optionalFieldOf("bodyMining", 0).forGetter(SkillTreeData::bodyMining),
                Codec.INT.optionalFieldOf("bodyCombat", 0).forGetter(SkillTreeData::bodyCombat),
                Codec.INT.optionalFieldOf("bodyHealth", 0).forGetter(SkillTreeData::bodyHealth),
                Codec.BOOL.optionalFieldOf("bodyDash", false).forGetter(SkillTreeData::bodyDash)
        ).apply(inst, SkillTreeData::new));

        public static final StreamCodec<ByteBuf, SkillTreeData> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public SkillTreeData decode(ByteBuf buf) {
                return new SkillTreeData(
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        buf.readBoolean()
                );
            }

            @Override
            public void encode(ByteBuf buf, SkillTreeData val) {
                buf.writeBoolean(val.magicLimit());
                buf.writeBoolean(val.magicMindful());
                buf.writeBoolean(val.soulLimit());
                buf.writeBoolean(val.bodyLimit());
                buf.writeBoolean(val.mindLimit());
                ByteBufCodecs.VAR_INT.encode(buf, val.bodySprint());
                ByteBufCodecs.VAR_INT.encode(buf, val.bodyJump());
                ByteBufCodecs.VAR_INT.encode(buf, val.bodyMining());
                ByteBufCodecs.VAR_INT.encode(buf, val.bodyCombat());
                ByteBufCodecs.VAR_INT.encode(buf, val.bodyHealth());
                buf.writeBoolean(val.bodyDash());
            }
        };

        public float sprintCostFactor() {
            return Math.max(0.65F, 1.0F - bodySprint * 0.10F);
        }

        public float jumpCostFactor() {
            return Math.max(0.65F, 1.0F - bodyJump * 0.10F);
        }
    }

    public static final LifeStatsData DEFAULT = new LifeStatsData(
            new AspectStat(false, 0, 0, 0.0F, false),
            new AspectStat(false, 0, 0, 0.0F, false),
            new AspectStat(true, 1, 0, 0.0F, false),
            new AspectStat(true, 1, 0, 0.0F, false),
            0,
            SkillTreeData.DEFAULT
    );

    public static final Codec<LifeStatsData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            AspectStat.CODEC.fieldOf("magic").forGetter(LifeStatsData::magic),
            AspectStat.CODEC.fieldOf("soul").forGetter(LifeStatsData::soul),
            AspectStat.CODEC.fieldOf("body").forGetter(LifeStatsData::body),
            AspectStat.CODEC.fieldOf("mind").forGetter(LifeStatsData::mind),
            Codec.INT.optionalFieldOf("skillPoints", 0).forGetter(LifeStatsData::skillPoints),
            SkillTreeData.CODEC.optionalFieldOf("tree", SkillTreeData.DEFAULT).forGetter(LifeStatsData::tree)
    ).apply(inst, LifeStatsData::new));

    public static final StreamCodec<ByteBuf, LifeStatsData> STREAM_CODEC = StreamCodec.composite(
            AspectStat.STREAM_CODEC, LifeStatsData::magic,
            AspectStat.STREAM_CODEC, LifeStatsData::soul,
            AspectStat.STREAM_CODEC, LifeStatsData::body,
            AspectStat.STREAM_CODEC, LifeStatsData::mind,
            ByteBufCodecs.VAR_INT, LifeStatsData::skillPoints,
            SkillTreeData.STREAM_CODEC, LifeStatsData::tree,
            LifeStatsData::new
    );

    public float magicMaxExhaustion() {
        return tree.magicLimit() ? 101.0F : 100.0F;
    }

    public float soulMaxExhaustion() {
        return tree.soulLimit() ? 101.0F : 100.0F;
    }

    public float bodyMaxExhaustion() {
        return tree.bodyLimit() ? 101.0F : 100.0F;
    }

    public float mindMaxExhaustion() {
        return tree.mindLimit() ? 101.0F : 100.0F;
    }

    public static int earnedPointsBetween(int oldLevel, int newLevel) {
        if (newLevel <= oldLevel) {
            return 0;
        }
        return (newLevel / 5) - (oldLevel / 5);
    }

    public LifeStatsData withMagic(AspectStat nextMagic) {
        int bonus = earnedPointsBetween(magic.level(), nextMagic.level());
        return new LifeStatsData(nextMagic, soul, body, mind, skillPoints + bonus, tree);
    }

    public LifeStatsData withSoul(AspectStat nextSoul) {
        int bonus = earnedPointsBetween(soul.level(), nextSoul.level());
        return new LifeStatsData(magic, nextSoul, body, mind, skillPoints + bonus, tree);
    }

    public LifeStatsData withBody(AspectStat nextBody) {
        int bonus = earnedPointsBetween(body.level(), nextBody.level());
        return new LifeStatsData(magic, soul, nextBody, mind, skillPoints + bonus, tree);
    }

    public LifeStatsData withMind(AspectStat nextMind) {
        int bonus = earnedPointsBetween(mind.level(), nextMind.level());
        return new LifeStatsData(magic, soul, body, nextMind, skillPoints + bonus, tree);
    }

    public LifeStatsData withTreePurchase(int cost, SkillTreeData nextTree) {
        return new LifeStatsData(magic, soul, body, mind, Math.max(0, skillPoints - cost), nextTree);
    }
}
