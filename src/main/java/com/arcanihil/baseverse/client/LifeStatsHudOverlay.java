package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.LifeStatsPayloads.SyncLifeStatsPayload;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsData.AspectStat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Renders the top-left "ИСТОЩЕНИЕ" HUD with 4 horizontal bars:
 * Magical Essence, Soul, Body, and Mind.
 * Locked aspects display chains and a padlock.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class LifeStatsHudOverlay {
    private static final int HUD_X = 8;
    private static final int HUD_Y = 8;
    private static final int BAR_WIDTH = 108;
    private static final int BAR_HEIGHT = 6;
    private static final int ROW_STEP = 18;

    private static LifeStatsData clientData = LifeStatsData.DEFAULT;

    public static void handleSync(SyncLifeStatsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientData = payload.data());
    }

    public static LifeStatsData getClientData() {
        return clientData;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        GuiGraphics g = event.getGuiGraphics();

        Component header = Component.translatable("hud.baseverse.exhaustion_title");
        g.drawString(mc.font, header, HUD_X, HUD_Y, 0xFFE5E7EB, true);

        int startY = HUD_Y + 12;
        renderBar(g, mc, HUD_X, startY, "hud.baseverse.stat.magic", clientData.magic(), 0xFFA855F7, 0xFF6B21A8);
        renderBar(g, mc, HUD_X, startY + ROW_STEP, "hud.baseverse.stat.soul", clientData.soul(), 0xFF38BDF8, 0xFF0369A1);
        renderBar(g, mc, HUD_X, startY + ROW_STEP * 2, "hud.baseverse.stat.body", clientData.body(), 0xFFEF4444, 0xFF991B1B);
        renderBar(g, mc, HUD_X, startY + ROW_STEP * 3, "hud.baseverse.stat.mind", clientData.mind(), 0xFFF59E0B, 0xFF92400E);
    }

    private static void renderBar(
            GuiGraphics g,
            Minecraft mc,
            int x,
            int y,
            String nameKey,
            AspectStat stat,
            int fillColor,
            int borderColor
    ) {
        Component name = Component.translatable(nameKey);
        int barY = y + 9;

        if (!stat.unlocked()) {
            g.drawString(mc.font, name, x, y, 0xFF71717A, true);
            g.fill(x, barY, x + BAR_WIDTH, barY + BAR_HEIGHT, 0xCC0C0D12);
            g.renderOutline(x - 1, barY - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2, 0xFF27272A);
            drawChainsAndPadlock(g, x, barY, BAR_WIDTH, BAR_HEIGHT);
            return;
        }

        g.drawString(mc.font, name, x, y, 0xFFE5E7EB, true);
        Component lvlText = Component.translatable("hud.baseverse.stat_level", stat.level());
        int lvlX = x + BAR_WIDTH - mc.font.width(lvlText);
        g.drawString(mc.font, lvlText, lvlX, y, 0xFFCBD5E1, true);

        g.fill(x, barY, x + BAR_WIDTH, barY + BAR_HEIGHT, 0xBB111318);
        g.renderOutline(x - 1, barY - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2, borderColor);

        float pct = Math.max(0.0F, Math.min(1.0F, stat.exhaustion() / 100.0F));
        int filled = Math.round(pct * BAR_WIDTH);
        if (filled > 0) {
            g.fill(x, barY, x + filled, barY + BAR_HEIGHT, fillColor);
        }
    }

    private static void drawChainsAndPadlock(GuiGraphics g, int x, int barY, int width, int height) {
        // Horizontal chain links along the bar
        for (int cx = x + 3; cx < x + width - 3; cx += 6) {
            g.fill(cx, barY + 1, cx + 4, barY + 2, 0xFF52525B);
            g.fill(cx + 1, barY + height - 2, cx + 5, barY + height - 1, 0xFF71717A);
        }

        // Diagonal crossed chain bands on left and right of the padlock
        int centerX = x + width / 2;
        for (int i = 0; i < height; i++) {
            int offset = i * 3;
            int lx1 = Math.max(x + 2, centerX - 24 + offset);
            int lx2 = Math.min(x + width - 4, centerX + 10 + offset);
            g.fill(lx1, barY + i, lx1 + 2, barY + i + 1, (i % 2 == 0) ? 0xFFA1A1AA : 0xFF52525B);
            g.fill(lx2, barY + height - 1 - i, lx2 + 2, barY + height - i, (i % 2 == 0) ? 0xFFA1A1AA : 0xFF52525B);
        }

        // Pixel-art padlock centered on the bar
        int lockX = centerX - 4;
        int lockY = barY - 2;

        // Shackle
        g.fill(lockX + 2, lockY - 2, lockX + 6, lockY - 1, 0xFFD4D4D8);
        g.fill(lockX + 1, lockY - 1, lockX + 2, lockY + 2, 0xFFA1A1AA);
        g.fill(lockX + 6, lockY - 1, lockX + 7, lockY + 2, 0xFFA1A1AA);

        // Lock body
        g.fill(lockX, lockY + 2, lockX + 8, lockY + 9, 0xFF78350F);
        g.fill(lockX + 1, lockY + 3, lockX + 7, lockY + 8, 0xFFD97706);

        // Keyhole
        g.fill(lockX + 3, lockY + 4, lockX + 5, lockY + 7, 0xFF18181B);
    }
}
