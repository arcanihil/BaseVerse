package com.arcanihil.baseverse.foundation;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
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
    DESTRUCTION(0, "destruction", ChatFormatting.RED),
    IDEAL(1, "ideal", ChatFormatting.GREEN),
    MAXIMUM(2, "maximum", ChatFormatting.DARK_GREEN),
    CREATION(3, "creation", ChatFormatting.AQUA),
    SIN(4, "sin", ChatFormatting.DARK_PURPLE),
    SYMMETRY(5, "symmetry", ChatFormatting.YELLOW),
    HOLINESS(6, "holiness", ChatFormatting.GOLD),
    NOTHINGNESS(7, "nothingness", ChatFormatting.BLUE),
    PRIMORDIAL(8, "primordial", ChatFormatting.LIGHT_PURPLE);

    public static final StringRepresentable.EnumCodec<Foundation> CODEC = StringRepresentable.fromEnum(Foundation::values);
    private static final IntFunction<Foundation> BY_ID = ByIdMap.continuous(Foundation::getOrdinalId, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, Foundation> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Foundation::getOrdinalId);

    private final int ordinalId;
    private final String id;
    private final ChatFormatting color;

    Foundation(int ordinalId, String id, ChatFormatting color) {
        this.ordinalId = ordinalId;
        this.id = id;
        this.color = color;
    }

    public int getOrdinalId() {
        return ordinalId;
    }

    public ChatFormatting getColor() {
        return color;
    }

    public MutableComponent getDisplayName() {
        return Component.translatable("foundation.baseverse." + id).withStyle(color);
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
