package com.arcanihil.baseverse.stats;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tracks all 4 parts of life (Magical Essence, Soul, Body, Mind),
 * each with its own level, XP, exhaustion, lockout state, per-tree skill points, and held item memory.
 */
public record LifeStatsData(
        AspectStat magic,
        AspectStat soul,
        AspectStat body,
        AspectStat mind,
        SkillTreeData tree,
        Set<String> heldItems
) {
    public static final List<String> MAGIC_SCHOOLS = List.of(
            "high", "ancient", "antimagic", "prayer", "cursed",
            "palace", "forbidden", "overwhelming", "world"
    );

    public record AspectStat(boolean unlocked, int level, int xp, float exhaustion, boolean exhausted, int points) {
        public static final Codec<AspectStat> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.BOOL.fieldOf("unlocked").forGetter(AspectStat::unlocked),
                Codec.INT.fieldOf("level").forGetter(AspectStat::level),
                Codec.INT.fieldOf("xp").forGetter(AspectStat::xp),
                Codec.FLOAT.fieldOf("exhaustion").forGetter(AspectStat::exhaustion),
                Codec.BOOL.optionalFieldOf("exhausted", false).forGetter(AspectStat::exhausted),
                Codec.INT.optionalFieldOf("points", 0).forGetter(AspectStat::points)
        ).apply(inst, AspectStat::new));

        public static final StreamCodec<ByteBuf, AspectStat> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, AspectStat::unlocked,
                ByteBufCodecs.VAR_INT, AspectStat::level,
                ByteBufCodecs.VAR_INT, AspectStat::xp,
                ByteBufCodecs.FLOAT, AspectStat::exhaustion,
                ByteBufCodecs.BOOL, AspectStat::exhausted,
                ByteBufCodecs.VAR_INT, AspectStat::points,
                AspectStat::new
        );

        public int requiredXp() {
            return Math.max(125, level * 125);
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
            return unlocked ? this : new AspectStat(true, 1, 0, exhaustion, exhausted, points + 1);
        }

        public AspectStat addXp(int amount) {
            if (!unlocked) {
                return unlock();
            }
            int newXp = xp + amount;
            int newLvl = level;
            while (newXp >= Math.max(125, newLvl * 125)) {
                newXp -= Math.max(125, newLvl * 125);
                newLvl++;
            }
            int gained = Math.max(0, newLvl - level);
            return new AspectStat(true, newLvl, newXp, exhaustion, exhausted, points + gained);
        }

        public AspectStat addEarlyMethodXp(int baseXp) {
            return addXp(calculateEarlyMethodXp(baseXp));
        }

        public AspectStat addWeightedEarlyMethodXp(int baseXp, float multiplier) {
            int earned = Math.max(1, Math.round(calculateEarlyMethodXp(baseXp) * Math.max(1.0F, multiplier)));
            return addXp(earned);
        }

        public AspectStat spendPoint() {
            return new AspectStat(unlocked, level, xp, exhaustion, exhausted, Math.max(0, points - 1));
        }

        public AspectStat addExhaustion(float baseAmount, float maxLimit) {
            float scaled = baseAmount * exhaustionMultiplier();
            float next = Math.max(0.0F, Math.min(maxLimit, exhaustion + scaled));
            boolean nextExhausted = exhausted || next >= maxLimit;
            return new AspectStat(unlocked, level, xp, next, nextExhausted, points);
        }

        public AspectStat recoverExhaustion(float amount) {
            if (exhaustion <= 0.0F && !exhausted) {
                return this;
            }
            float next = Math.max(0.0F, exhaustion - amount);
            boolean nextExhausted = exhausted && next > 0.0F;
            return new AspectStat(unlocked, level, xp, next, nextExhausted, points);
        }

        public AspectStat clearExhaustion() {
            if (exhaustion <= 0.0F && !exhausted) {
                return this;
            }
            return new AspectStat(unlocked, level, xp, 0.0F, false, points);
        }

        public AspectStat addPoints(int amount) {
            if (amount <= 0) {
                return this;
            }
            return new AspectStat(unlocked, level, xp, exhaustion, exhausted, points + amount);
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
            boolean bodyDash,
            Map<String, Integer> bodyNodes,
            Map<String, Integer> magicNodes,
            Map<String, String> numpadSpells
    ) {
        public static final SkillTreeData DEFAULT = new SkillTreeData(
                false, false, false, false, false,
                0, 0, 0, 0, 0, false, Map.of(), Map.of(), Map.of()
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
                Codec.BOOL.optionalFieldOf("bodyDash", false).forGetter(SkillTreeData::bodyDash),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("bodyNodes", Map.of()).forGetter(SkillTreeData::bodyNodes),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("magicNodes", Map.of()).forGetter(SkillTreeData::magicNodes),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("numpadSpells", Map.of()).forGetter(SkillTreeData::numpadSpells)
        ).apply(inst, SkillTreeData::new));

        public static final StreamCodec<ByteBuf, SkillTreeData> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public SkillTreeData decode(ByteBuf buf) {
                boolean ml = buf.readBoolean();
                boolean mm = buf.readBoolean();
                boolean sl = buf.readBoolean();
                boolean bl = buf.readBoolean();
                boolean mil = buf.readBoolean();
                int bs = ByteBufCodecs.VAR_INT.decode(buf);
                int bj = ByteBufCodecs.VAR_INT.decode(buf);
                int bm = ByteBufCodecs.VAR_INT.decode(buf);
                int bc = ByteBufCodecs.VAR_INT.decode(buf);
                int bh = ByteBufCodecs.VAR_INT.decode(buf);
                boolean bd = buf.readBoolean();
                int bodySize = ByteBufCodecs.VAR_INT.decode(buf);
                Map<String, Integer> bNodes = new HashMap<>(bodySize);
                for (int i = 0; i < bodySize; i++) {
                    String k = ByteBufCodecs.STRING_UTF8.decode(buf);
                    int v = ByteBufCodecs.VAR_INT.decode(buf);
                    bNodes.put(k, v);
                }
                int mapSize = ByteBufCodecs.VAR_INT.decode(buf);
                Map<String, Integer> nodes = new HashMap<>(mapSize);
                for (int i = 0; i < mapSize; i++) {
                    String k = ByteBufCodecs.STRING_UTF8.decode(buf);
                    int v = ByteBufCodecs.VAR_INT.decode(buf);
                    nodes.put(k, v);
                }
                int numSize = ByteBufCodecs.VAR_INT.decode(buf);
                Map<String, String> numpad = new HashMap<>(numSize);
                for (int i = 0; i < numSize; i++) {
                    String k = ByteBufCodecs.STRING_UTF8.decode(buf);
                    String v = ByteBufCodecs.STRING_UTF8.decode(buf);
                    numpad.put(k, v);
                }
                return new SkillTreeData(ml, mm, sl, bl, mil, bs, bj, bm, bc, bh, bd,
                        Map.copyOf(bNodes), Map.copyOf(nodes), Map.copyOf(numpad));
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
                Map<String, Integer> bNodes = val.bodyNodes();
                ByteBufCodecs.VAR_INT.encode(buf, bNodes.size());
                for (Map.Entry<String, Integer> e : bNodes.entrySet()) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, e.getKey());
                    ByteBufCodecs.VAR_INT.encode(buf, e.getValue());
                }
                Map<String, Integer> nodes = val.magicNodes();
                ByteBufCodecs.VAR_INT.encode(buf, nodes.size());
                for (Map.Entry<String, Integer> e : nodes.entrySet()) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, e.getKey());
                    ByteBufCodecs.VAR_INT.encode(buf, e.getValue());
                }
                Map<String, String> numpad = val.numpadSpells();
                ByteBufCodecs.VAR_INT.encode(buf, numpad.size());
                for (Map.Entry<String, String> e : numpad.entrySet()) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, e.getKey());
                    ByteBufCodecs.STRING_UTF8.encode(buf, e.getValue());
                }
            }
        };

        public int bodyNodeRank(String id) {
            return bodyNodes.getOrDefault(id, 0);
        }

        public int bodyWindStep() {
            return bodyNodeRank("body_wind_step");
        }

        public int bodyFeatherLanding() {
            return bodyNodeRank("body_feather_landing");
        }

        public int bodySecondWind() {
            return bodyNodeRank("body_second_wind");
        }

        public int bodyIronSkin() {
            return bodyNodeRank("body_iron_skin");
        }

        public int bodyTitansGrip() {
            return bodyNodeRank("body_titans_grip");
        }

        public int bodyBloodlust() {
            return bodyNodeRank("body_bloodlust");
        }

        public SkillTreeData withBodyNodeRank(String id, int rank) {
            Map<String, Integer> copy = new HashMap<>(bodyNodes);
            copy.put(id, rank);
            return new SkillTreeData(magicLimit, magicMindful, soulLimit, bodyLimit, mindLimit,
                    bodySprint, bodyJump, bodyMining, bodyCombat, bodyHealth, bodyDash,
                    Map.copyOf(copy), magicNodes, numpadSpells);
        }

        public SkillTreeData withCoreFlags(
                boolean nextMagicLimit, boolean nextMagicMindful, boolean nextSoulLimit,
                boolean nextBodyLimit, boolean nextMindLimit,
                int nextSprint, int nextJump, int nextMining, int nextCombat, int nextHealth, boolean nextDash) {
            return new SkillTreeData(nextMagicLimit, nextMagicMindful, nextSoulLimit, nextBodyLimit, nextMindLimit,
                    nextSprint, nextJump, nextMining, nextCombat, nextHealth, nextDash,
                    bodyNodes, magicNodes, numpadSpells);
        }

        public int magicNodeRank(String id) {
            return magicNodes.getOrDefault(id, 0);
        }

        public String getNumpadSpell(int slot) {
            return numpadSpells.getOrDefault(String.valueOf(slot), "");
        }

        public SkillTreeData withMagicNodeUnlocked(String id) {
            Map<String, Integer> copy = new HashMap<>(magicNodes);
            copy.put(id, 1);
            return new SkillTreeData(magicLimit, magicMindful, soulLimit, bodyLimit, mindLimit,
                    bodySprint, bodyJump, bodyMining, bodyCombat, bodyHealth, bodyDash,
                    bodyNodes, Map.copyOf(copy), numpadSpells);
        }

        public SkillTreeData withNumpadSpell(int slot, String spellId) {
            Map<String, String> copy = new HashMap<>(numpadSpells);
            if (spellId == null || spellId.isEmpty()) {
                copy.remove(String.valueOf(slot));
            } else {
                copy.put(String.valueOf(slot), spellId);
            }
            return new SkillTreeData(magicLimit, magicMindful, soulLimit, bodyLimit, mindLimit,
                    bodySprint, bodyJump, bodyMining, bodyCombat, bodyHealth, bodyDash,
                    bodyNodes, magicNodes, Map.copyOf(copy));
        }

        public int schoolLevel(String school) {
            int lvl = 0;
            if (magicNodeRank("ms_" + school + "_low") > 0) lvl++;
            if (magicNodeRank("ms_" + school + "_scholar") > 0) lvl++;
            if (magicNodeRank("ms_" + school + "_core") > 0) lvl++;
            if (magicNodeRank("ms_" + school + "_extreme") > 0) lvl++;
            return lvl;
        }

        public float schoolExhaustionFactor(String school) {
            return Math.max(0.60F, 1.0F - schoolLevel(school) * 0.08F);
        }

        public float circleSpeedMultiplier(String school) {
            int count = 0;
            for (String tier : List.of("low", "scholar", "core", "extreme")) {
                if (magicNodeRank("ms_" + school + "_" + tier + "_cspeed") > 0) {
                    count++;
                }
            }
            return Math.max(0.40F, 1.0F - count * 0.15F);
        }

        public int bonusMagicLimit() {
            int bonus = 0;
            for (Map.Entry<String, Integer> e : magicNodes.entrySet()) {
                if (e.getValue() <= 0) {
                    continue;
                }
                String k = e.getKey();
                if (k.endsWith("_res1")) {
                    bonus += 3;
                } else if (k.endsWith("_res2")) {
                    bonus += 5;
                } else if (k.endsWith("_res3")) {
                    bonus += 8;
                } else if (k.startsWith("magic_res_")) {
                    bonus += 3;
                }
            }
            return bonus;
        }

        public float sprintCostFactor() {
            return Math.max(0.75F, 1.0F - bodySprint * 0.06F);
        }

        public float jumpCostFactor() {
            return Math.max(0.75F, 1.0F - bodyJump * 0.06F);
        }

        public float miningCostFactor() {
            return Math.max(0.75F, 1.0F - bodyMining * 0.06F);
        }

        public float bodyRecoveryMultiplier() {
            return 1.0F + bodySecondWind() * 0.20F;
        }
    }

    public static final LifeStatsData DEFAULT = new LifeStatsData(
            new AspectStat(false, 0, 0, 0.0F, false, 0),
            new AspectStat(false, 0, 0, 0.0F, false, 0),
            new AspectStat(true, 1, 0, 0.0F, false, 0),
            new AspectStat(true, 1, 0, 0.0F, false, 0),
            SkillTreeData.DEFAULT,
            Set.of()
    );

    public static final Codec<LifeStatsData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            AspectStat.CODEC.fieldOf("magic").forGetter(LifeStatsData::magic),
            AspectStat.CODEC.fieldOf("soul").forGetter(LifeStatsData::soul),
            AspectStat.CODEC.fieldOf("body").forGetter(LifeStatsData::body),
            AspectStat.CODEC.fieldOf("mind").forGetter(LifeStatsData::mind),
            SkillTreeData.CODEC.optionalFieldOf("tree", SkillTreeData.DEFAULT).forGetter(LifeStatsData::tree),
            Codec.STRING.listOf().optionalFieldOf("heldItems", List.of()).xmap(Set::copyOf, List::copyOf).forGetter(LifeStatsData::heldItems)
    ).apply(inst, LifeStatsData::new));

    public static final StreamCodec<ByteBuf, LifeStatsData> STREAM_CODEC = StreamCodec.composite(
            AspectStat.STREAM_CODEC, LifeStatsData::magic,
            AspectStat.STREAM_CODEC, LifeStatsData::soul,
            AspectStat.STREAM_CODEC, LifeStatsData::body,
            AspectStat.STREAM_CODEC, LifeStatsData::mind,
            SkillTreeData.STREAM_CODEC, LifeStatsData::tree,
            ByteBufCodecs.collection(HashSet::new, ByteBufCodecs.STRING_UTF8).map(Set::copyOf, HashSet::new), LifeStatsData::heldItems,
            LifeStatsData::new
    );

    public boolean hasHeldItem(ResourceLocation id) {
        return id != null && heldItems.contains(id.toString());
    }

    public LifeStatsData withHeldItem(ResourceLocation id) {
        if (id == null) {
            return this;
        }
        String key = id.toString();
        if (heldItems.contains(key)) {
            return this;
        }
        Set<String> copy = new HashSet<>(heldItems);
        copy.add(key);
        return new LifeStatsData(magic, soul, body, mind, tree, Set.copyOf(copy));
    }

    public float magicMaxExhaustion() {
        return 100.0F + (tree.magicLimit() ? 5.0F : 0.0F) + tree.bonusMagicLimit();
    }

    public float soulMaxExhaustion() {
        return tree.soulLimit() ? 105.0F : 100.0F;
    }

    public float bodyMaxExhaustion() {
        return tree.bodyLimit() ? 105.0F : 100.0F;
    }

    public float mindMaxExhaustion() {
        return tree.mindLimit() ? 105.0F : 100.0F;
    }

    public LifeStatsData withMagic(AspectStat nextMagic) {
        return new LifeStatsData(nextMagic, soul, body, mind, tree, heldItems);
    }

    public LifeStatsData withSoul(AspectStat nextSoul) {
        return new LifeStatsData(magic, nextSoul, body, mind, tree, heldItems);
    }

    public LifeStatsData withBody(AspectStat nextBody) {
        return new LifeStatsData(magic, soul, nextBody, mind, tree, heldItems);
    }

    public LifeStatsData withMind(AspectStat nextMind) {
        return new LifeStatsData(magic, soul, body, nextMind, tree, heldItems);
    }

    public LifeStatsData withTree(SkillTreeData nextTree) {
        return new LifeStatsData(magic, soul, body, mind, nextTree, heldItems);
    }
}
