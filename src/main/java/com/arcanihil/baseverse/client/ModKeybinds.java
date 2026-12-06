package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.LifeStatsPayloads.ActivateBodyDashPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Registers keybinds for opening the Perks & Abilities screen (P)
 * and triggering Body Dash (V).
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class ModKeybinds {
    public static final KeyMapping OPEN_PERKS = new KeyMapping(
            "key.baseverse.open_perks",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_P,
            "key.categories.baseverse"
    );

    public static final KeyMapping BODY_DASH = new KeyMapping(
            "key.baseverse.body_dash",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.baseverse"
    );

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_PERKS);
        event.register(BODY_DASH);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }

        while (OPEN_PERKS.consumeClick()) {
            mc.setScreen(new PerksScreen());
        }

        while (BODY_DASH.consumeClick()) {
            if (LifeStatsHudOverlay.getClientData().bodyPerks().dashUnlocked()) {
                PacketDistributor.sendToServer(new ActivateBodyDashPayload());
            }
        }
    }
}
