package com.arcanihil.baseverse.foundation;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

import java.util.function.IntFunction;

/**
 * Represents the fundamental BaseVerse attribute ("Основа") bound to core materials.
 */
public enum Foundation implements StringRepresentable {
    DESTRUCTION(0, "destruction", 0xFF243B), // Алый
    IDEAL(1, "ideal", 0x2ECC71),             // Изумрудный
    MAXIMUM(2, "maximum", 0x0B7A3E),         // Тёмно-зелёный
    CREATION(3, "creation", 0xFFFFFF),       // Белый
    SIN(4, "sin", 0x1A1A22),                 // Чёрный
    SYMMETRY(5, "symmetry", 0xC89EFF),       // Сиреневый
    HOLINESS(6, "holiness", 0xFFBD2E),       // Золотой
    NOTHINGNESS(7, "nothingness", 0x5CE6CC), // Аквамариновый
    PRIMORDIAL(8, "primordial", 0x7A28B8);   // Тёмно-фиолетовый

    public static final Codec<Foundation> CODEC = StringRepresentable.fromEnum(Foundation::values);
    private static final IntFunction<Foundation> BY_ID = ByIdMap.continuous(Foundation::getOrdinalId, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, Foundation> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Foundation::getOrdinalId);

    private final int ordinalId;
    private final String id;
    private final int rgbColor;

    Foundation(int ordinalId, String id, int rgbColor) {
        this.ordinalId = ordinalId;
        this.id = id;
        this.rgbColor = rgbColor;
    }

    public int getOrdinalId() {
        return ordinalId;
    }

    public int getRgbColor() {
        return rgbColor;
    }

    public MutableComponent getDisplayName() {
        return Component.translatable("foundation.baseverse." + id).withColor(rgbColor);
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
