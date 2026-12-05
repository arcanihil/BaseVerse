package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.client.SymmetryScreen;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-side handler for opening the Symmetry GameRules screen.
 */
public class SymmetryClientHandler {
    public static void handleOpenScreen(SymmetryPayloads.OpenSymmetryScreenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> Minecraft.getInstance().setScreen(new SymmetryScreen(payload.rules())));
    }
}
