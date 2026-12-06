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
 * Renders the framed top-left "ИСТОЩЕНИЕ" HUD with 4 styled horizontal bars,
 * pixel-art aspect emblems, 3D beveled fills, burnout indicators, and chains/padlock for locked stats.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class LifeStatsHudOverlay {
    private static final int PANEL_X = 6;
    private static final int PANEL_Y = 6;
    private static final int PANEL_W = 136;
    private static final int PANEL_H = 100;

    private static final int CONTENT_X = PANEL_X + 10;
    private static final int BAR_WIDTH = 116;
    private static final int BAR_HEIGHT = 7;
    private static final int ROW_STEP = 20;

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

        // Outer cosmic-arcane card background & double frame
        g.fillGradient(PANEL_X, PANEL_Y, PANEL_X + PANEL_W, PANEL_Y + PANEL_H, 0xD2070914, 0xD2120B22);
        g.renderOutline(PANEL_X - 1, PANEL_Y - 1, PANEL_W + 2, PANEL_H + 2, 0xFF040508);
        g.renderOutline(PANEL_X, PANEL_Y, PANEL_W, PANEL_H, 0xFF3B2D66);

        // Corner rivets
        drawCornerRivet(g, PANEL_X + 2, PANEL_Y + 2);
        drawCornerRivet(g, PANEL_X + PANEL_W - 4, PANEL_Y + 2);
        drawCornerRivet(g, PANEL_X + 2, PANEL_Y + PANEL_H - 4);
        drawCornerRivet(g, PANEL_X + PANEL_W - 4, PANEL_Y + PANEL_H - 4);

        // Header banner
        g.fill(PANEL_X + 1, PANEL_Y + 1, PANEL_X + PANEL_W - 1, PANEL_Y + 14, 0xB0141824);
        Component header = Component.translatable("hud.baseverse.exhaustion_title");
        int headerX = PANEL_X + (PANEL_W - mc.font.width(header)) / 2;
        g.drawString(mc.font, header, headerX, PANEL_Y + 4, 0xFFF1E8FF, true);

        // Decorative divider under header
        g.fill(PANEL_X + 6, PANEL_Y + 15, PANEL_X + PANEL_W - 6, PANEL_Y + 16, 0xFF2A3042);
        g.fill(PANEL_X + PANEL_W / 2 - 18, PANEL_Y + 15, PANEL_X + PANEL_W / 2 + 18, PANEL_Y + 16, 0xFF7C3AED);

        int startY = PANEL_Y + 20;
        renderBar(g, mc, CONTENT_X, startY, "hud.baseverse.stat.magic", clientData.magic(),
                clientData.magicMaxExhaustion(), 0xFFA855F7, 0xFFD8B4FE, 0xFF6B21A8);
        renderBar(g, mc, CONTENT_X, startY + ROW_STEP, "hud.baseverse.stat.soul", clientData.soul(),
                clientData.soulMaxExhaustion(), 0xFF38BDF8, 0xFFBAE6FD, 0xFF0369A1);
        renderBar(g, mc, CONTENT_X, startY + ROW_STEP * 2, "hud.baseverse.stat.body", clientData.body(),
                clientData.bodyMaxExhaustion(), 0xFFEF4444, 0xFFFCA5A5, 0xFF991B1B);
        renderBar(g, mc, CONTENT_X, startY + ROW_STEP * 3, "hud.baseverse.stat.mind", clientData.mind(),
                clientData.mindMaxExhaustion(), 0xFFF59E0B, 0xFFFDE68A, 0xFF92400E);
    }

    private static void drawCornerRivet(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 2, y + 2, 0xFF22D3EE);
        g.fill(x, y, x + 1, y + 1, 0xFFE9D5FF);
    }

    private static void renderBar(
            GuiGraphics g,
            Minecraft mc,
            int x,
            int y,
            String nameKey,
            AspectStat stat,
            float maxLimit,
            int fillColor,
            int highlightColor,
            int borderColor
    ) {
        Component name = Component.translatable(nameKey);
        int barY = y + 10;

        // Small 5x5 emblem dot next to the aspect name
        int dotColor = !stat.unlocked() ? 0xFF52525B : (stat.exhausted() ? 0xFFEF4444 : fillColor);
        g.fill(x, y + 2, x + 4, y + 6, dotColor);
        g.fill(x + 1, y + 1, x + 3, y + 7, dotColor);

        if (!stat.unlocked()) {
            g.drawString(mc.font, name, x + 7, y, 0xFF71717A, true);
            g.fill(x, barY, x + BAR_WIDTH, barY + BAR_HEIGHT, 0xDD07080C);
            g.renderOutline(x - 1, barY - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2, 0xFF27272A);
            drawChainsAndPadlock(g, x, barY, BAR_WIDTH, BAR_HEIGHT);
            return;
        }

        int nameColor = stat.exhausted() ? 0xFFFCA5A5 : 0xFFE2E8F0;
        g.drawString(mc.font, name, x + 7, y, nameColor, true);

        Component rightText = stat.exhausted()
                ? Component.translatable("hud.baseverse.stat_recovering")
                : Component.translatable("hud.baseverse.stat_level", stat.level());
        int rightColor = stat.exhausted() ? 0xFFF87171 : 0xFFCBD5E1;
        int rightX = x + BAR_WIDTH - mc.font.width(rightText);
        g.drawString(mc.font, rightText, rightX, y, rightColor, true);

        int activeBorder = stat.exhausted() ? 0xFFDC2626 : borderColor;
        g.fill(x, barY, x + BAR_WIDTH, barY + BAR_HEIGHT, 0xDD07080C);
        g.renderOutline(x - 1, barY - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2, activeBorder);

        float pct = Math.max(0.0F, Math.min(1.0F, stat.exhaustion() / Math.max(1.0F, maxLimit)));
        int filled = Math.round(pct * BAR_WIDTH);
        if (filled > 0) {
            int barBase = stat.exhausted() ? 0xFFDC2626 : fillColor;
            int barTop = stat.exhausted() ? 0xFFFCA5A5 : highlightColor;
            g.fill(x, barY, x + filled, barY + BAR_HEIGHT, barBase);
            g.fill(x, barY, x + filled, barY + 2, barTop);
            g.fill(x, barY + BAR_HEIGHT - 1, x + filled, barY + BAR_HEIGHT, 0x55000000);
        }

        // Subtle 25% / 50% / 75% tick marks
        for (int q = 1; q <= 3; q++) {
            int tx = x + (BAR_WIDTH * q) / 4;
            g.fill(tx, barY + 1, tx + 1, barY + BAR_HEIGHT - 1, 0x44000000);
        }
    }

    private static void drawChainsAndPadlock(GuiGraphics g, int x, int barY, int width, int height) {
        for (int cx = x + 3; cx < x + width - 3; cx += 6) {
            g.fill(cx, barY + 1, cx + 4, barY + 2, 0xFF52525B);
            g.fill(cx + 1, barY + height - 2, cx + 5, barY + height - 1, 0xFF71717A);
        }

        int centerX = x + width / 2;
        for (int i = 0; i < height; i++) {
            int offset = i * 3;
            int lx1 = Math.max(x + 2, centerX - 28 + offset);
            int lx2 = Math.min(x + width - 4, centerX + 12 + offset);
            int linkColor = (i % 2 == 0) ? 0xFFA1A1AA : 0xFF52525B;
            g.fill(lx1, barY + i, lx1 + 2, barY + i + 1, linkColor);
            g.fill(lx2, barY + height - 1 - i, lx2 + 2, barY + height - i, linkColor);
        }

        int lockX = centerX - 4;
        int lockY = barY - 2;

        // Shackle
        g.fill(lockX + 2, lockY - 2, lockX + 6, lockY - 1, 0xFFE4E4E7);
        g.fill(lockX + 1, lockY - 1, lockX + 2, lockY + 2, 0xFFA1A1AA);
        g.fill(lockX + 6, lockY - 1, lockX + 7, lockY + 2, 0xFFA1A1AA);

        // Lock body with gold highlight
        g.fill(lockX, lockY + 2, lockX + 8, lockY + 9, 0xFF78350F);
        g.fill(lockX + 1, lockY + 3, lockX + 7, lockY + 8, 0xFFD97706);
        g.fill(lockX + 1, lockY + 3, lockX + 7, lockY + 4, 0xFFFBBF24);

        // Keyhole
        g.fill(lockX + 3, lockY + 4, lockX + 5, lockY + 7, 0xFF18181B);
    }
}
