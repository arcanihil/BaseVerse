package com.arcanihil.baseverse.path;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

import java.util.function.IntFunction;

/**
 * The three progression paths of BaseVerse (plus NONE before selection).
 */
public enum StudyPath implements StringRepresentable {
    NONE(0, "none", 0xAAAAAA),
    MAGICAL(1, "magical", 0xA855F7),
    TECHNICAL(2, "technical", 0x2ECC71),
    TECHNOMAGICAL(3, "technomagical", 0xE879F9);

    public static final StringRepresentable.EnumCodec<StudyPath> CODEC = StringRepresentable.fromEnum(StudyPath::values);
    private static final IntFunction<StudyPath> BY_ID = ByIdMap.continuous(StudyPath::getOrdinalId, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, StudyPath> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, StudyPath::getOrdinalId);

    private final int ordinalId;
    private final String id;
    private final int color;

    StudyPath(int ordinalId, String id, int color) {
        this.ordinalId = ordinalId;
        this.id = id;
        this.color = color;
    }

    public int getOrdinalId() {
        return ordinalId;
    }

    public int getColor() {
        return color;
    }

    public String getId() {
        return id;
    }

    public MutableComponent getDisplayName() {
        return Component.translatable("path.baseverse." + id).withColor(color);
    }

    public MutableComponent getEmpireName() {
        return Component.translatable("path.baseverse." + id + ".empire");
    }

    public MutableComponent getDescription() {
        return Component.translatable("path.baseverse." + id + ".desc");
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
