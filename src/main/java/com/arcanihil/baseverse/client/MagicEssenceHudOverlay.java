package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.magic.MagicEssenceData;
import com.arcanihil.baseverse.network.MagicPayloads.SyncMagicEssencePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client state & compact HUD bar for awakened Magical Essence ("Магическая Сущность").
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class MagicEssenceHudOverlay {
    private static MagicEssenceData clientData = MagicEssenceData.DEFAULT;

    public static void handleSync(SyncMagicEssencePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientData = payload.data());
    }

    public static MagicEssenceData getClientData() {
        return clientData;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !clientData.awakened() || mc.options.hideGui) {
            return;
        }

        GuiGraphics g = event.getGuiGraphics();
        int x = 10;
        int y = 10;
        int barW = 92;
        int barH = 6;

        Component label = Component.translatable("hud.baseverse.magic_essence", clientData.level());
        g.drawString(mc.font, label, x, y, 0xD89EFF, true);

        int barY = y + 11;
        g.fill(x, barY, x + barW, barY + barH, 0xAA160824);
        g.renderOutline(x - 1, barY - 1, barW + 2, barH + 2, 0xFF7A28B8);

        int req = clientData.requiredXpForNextLevel();
        int filled = Math.min(barW, (int) ((clientData.experience() / (float) req) * barW));
        if (filled > 0) {
            g.fill(x, barY, x + filled, barY + barH, 0xFFA855F7);
        }
    }
}
