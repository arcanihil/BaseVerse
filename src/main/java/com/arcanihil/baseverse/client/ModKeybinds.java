package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.HighMagicPayloads.CastNonVerbalSpellPayload;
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
 * Registers keybinds for Perks & Abilities (P), Body Dash (V),
 * and Numpad 1..9 Non-Verbal spell slots.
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

    public static final KeyMapping[] NUMPAD_SPELLS = new KeyMapping[9];

    static {
        int[] kpKeys = {
                GLFW.GLFW_KEY_KP_1, GLFW.GLFW_KEY_KP_2, GLFW.GLFW_KEY_KP_3,
                GLFW.GLFW_KEY_KP_4, GLFW.GLFW_KEY_KP_5, GLFW.GLFW_KEY_KP_6,
                GLFW.GLFW_KEY_KP_7, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_KEY_KP_9
        };
        for (int i = 0; i < 9; i++) {
            NUMPAD_SPELLS[i] = new KeyMapping(
                    "key.baseverse.numpad_" + (i + 1),
                    InputConstants.Type.KEYSYM,
                    kpKeys[i],
                    "key.categories.baseverse"
            );
        }
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_PERKS);
        event.register(BODY_DASH);
        for (KeyMapping km : NUMPAD_SPELLS) {
            event.register(km);
        }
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
            if (LifeStatsHudOverlay.getClientData().tree().bodyDash()) {
                PacketDistributor.sendToServer(new ActivateBodyDashPayload());
            }
        }

        for (int i = 0; i < 9; i++) {
            while (NUMPAD_SPELLS[i].consumeClick()) {
                int slot = i + 1;
                if (!LifeStatsHudOverlay.getClientData().tree().getNumpadSpell(slot).isEmpty()) {
                    PacketDistributor.sendToServer(new CastNonVerbalSpellPayload(slot));
                }
            }
        }
    }
}
