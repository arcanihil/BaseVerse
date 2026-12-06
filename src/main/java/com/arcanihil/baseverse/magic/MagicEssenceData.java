package com.arcanihil.baseverse.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Tracks a player's awakened Magical Essence ("Магическая Сущность"), its level, and training XP.
 */
public record MagicEssenceData(boolean awakened, int level, int experience) {
    public static final MagicEssenceData DEFAULT = new MagicEssenceData(false, 0, 0);

    public static final Codec<MagicEssenceData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.BOOL.fieldOf("awakened").forGetter(MagicEssenceData::awakened),
            Codec.INT.fieldOf("level").forGetter(MagicEssenceData::level),
            Codec.INT.fieldOf("experience").forGetter(MagicEssenceData::experience)
    ).apply(inst, MagicEssenceData::new));

    public static final StreamCodec<ByteBuf, MagicEssenceData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MagicEssenceData::awakened,
            ByteBufCodecs.VAR_INT, MagicEssenceData::level,
            ByteBufCodecs.VAR_INT, MagicEssenceData::experience,
            MagicEssenceData::new
    );

    public int requiredXpForNextLevel() {
        return Math.max(100, level * 100);
    }

    public MagicEssenceData awaken() {
        if (awakened) {
            return this;
        }
        return new MagicEssenceData(true, 1, 0);
    }

    public MagicEssenceData addExperience(int amount) {
        if (!awakened) {
            return awaken();
        }
        int newXp = experience + amount;
        int newLevel = level;
        while (newXp >= Math.max(100, newLevel * 100)) {
            newXp -= Math.max(100, newLevel * 100);
            newLevel++;
        }
        return new MagicEssenceData(true, newLevel, newXp);
    }
}
