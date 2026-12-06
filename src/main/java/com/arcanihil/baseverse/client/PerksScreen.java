package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.network.LifeStatsPayloads.UpgradeBodyPerkPayload;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsData.AspectStat;
import com.arcanihil.baseverse.stats.LifeStatsData.BodyPerks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Perks & Abilities screen opened via [P], starting with the Body tree.
 */
public class PerksScreen extends Screen {
    private static final int GUI_W = 320;
    private static final int GUI_H = 224;

    private enum Tab {
        BODY, MAGIC, SOUL, MIND
    }

    private Tab activeTab = Tab.BODY;
    private int left;
    private int top;
    private LifeStatsData lastSyncedData;

    public PerksScreen() {
        super(Component.translatable("screen.baseverse.perks.title"));
    }

    @Override
    protected void init() {
        this.left = (this.width - GUI_W) / 2;
        this.top = (this.height - GUI_H) / 2;
        rebuildWidgetsForTab();
    }

    private void rebuildWidgetsForTab() {
        this.clearWidgets();
        this.lastSyncedData = LifeStatsHudOverlay.getClientData();

        // Category tabs at top
        int tabW = 72;
        int tabY = top + 26;
        int tabStartX = left + 12;
        addTabButton(tabStartX, tabY, tabW, Tab.BODY, "hud.baseverse.stat.body");
        addTabButton(tabStartX + 75, tabY, tabW, Tab.MAGIC, "hud.baseverse.stat.magic");
        addTabButton(tabStartX + 150, tabY, tabW, Tab.SOUL, "hud.baseverse.stat.soul");
        addTabButton(tabStartX + 225, tabY, tabW, Tab.MIND, "hud.baseverse.stat.mind");

        if (activeTab == Tab.BODY) {
            LifeStatsData data = LifeStatsHudOverlay.getClientData();
            BodyPerks perks = data.bodyPerks();
            int points = data.skillPoints();

            addPerkButton("stamina", perks.staminaRank(), 3, points, left + 226, top + 72);
            addPerkButton("strength", perks.strengthRank(), 3, points, left + 226, top + 102);
            addPerkButton("health", perks.healthRank(), 3, points, left + 226, top + 132);
            addPerkButton("mining", perks.miningRank(), 3, points, left + 226, top + 162);
            addPerkButton("dash", perks.dashUnlocked() ? 1 : 0, 1, points, left + 226, top + 192);
        }
    }

    private void addTabButton(int x, int y, int w, Tab tab, String key) {
        Button btn = Button.builder(Component.translatable(key), b -> {
            this.activeTab = tab;
            rebuildWidgetsForTab();
        }).bounds(x, y, w, 18).build();
        btn.active = (this.activeTab != tab);
        this.addRenderableWidget(btn);
    }

    private void addPerkButton(String perkId, int rank, int maxRank, int points, int x, int y) {
        Component label = rank >= maxRank
                ? Component.translatable("screen.baseverse.perks.maxed")
                : Component.translatable("screen.baseverse.perks.upgrade");
        Button btn = Button.builder(label, b -> {
            PacketDistributor.sendToServer(new UpgradeBodyPerkPayload(perkId));
            // Optimistic refresh happens when sync arrives, or reopen
        }).bounds(x, y, 80, 18).build();
        btn.active = (rank < maxRank && points > 0);
        this.addRenderableWidget(btn);
    }

    @Override
    public void tick() {
        super.tick();
        if (activeTab == Tab.BODY && !LifeStatsHudOverlay.getClientData().equals(lastSyncedData)) {
            rebuildWidgetsForTab();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);

        // Main panel frame
        g.fill(left, top, left + GUI_W, top + GUI_H, 0xE60B0D14);
        g.renderOutline(left - 1, top - 1, GUI_W + 2, GUI_H + 2, 0xFF040508);
        g.renderOutline(left, top, GUI_W, GUI_H, 0xFF333952);

        // Title & Skill Points header
        g.fill(left + 1, top + 1, left + GUI_W - 1, top + 21, 0xCC151824);
        g.drawString(this.font, this.title, left + 12, top + 7, 0xFFF3E8FF, true);

        LifeStatsData data = LifeStatsHudOverlay.getClientData();
        Component ptsText = Component.translatable("screen.baseverse.perks.points", data.skillPoints());
        int ptsX = left + GUI_W - 12 - this.font.width(ptsText);
        g.drawString(this.font, ptsText, ptsX, top + 7, data.skillPoints() > 0 ? 0xFFFBBF24 : 0xFF94A3B8, true);

        super.render(g, mouseX, mouseY, partialTick);

        if (activeTab == Tab.BODY) {
            renderBodyTab(g, data);
        } else {
            AspectStat stat = switch (activeTab) {
                case MAGIC -> data.magic();
                case SOUL -> data.soul();
                case MIND -> data.mind();
                default -> data.body();
            };
            Component msg = stat.unlocked()
                    ? Component.translatable("screen.baseverse.perks.coming_soon")
                    : Component.translatable("screen.baseverse.perks.locked_aspect");
            int mx = left + (GUI_W - this.font.width(msg)) / 2;
            g.drawString(this.font, msg, mx, top + 120, 0xFF94A3B8, true);
        }
    }

    private void renderBodyTab(GuiGraphics g, LifeStatsData data) {
        AspectStat body = data.body();
        BodyPerks perks = data.bodyPerks();

        Component info = Component.translatable("screen.baseverse.perks.body_status",
                body.level(), body.xp(), body.requiredXp());
        g.drawString(this.font, info, left + 12, top + 52, 0xFFFCA5A5, true);

        List<PerkRow> rows = List.of(
                new PerkRow("perk.baseverse.body.stamina", "perk.baseverse.body.stamina.desc", perks.staminaRank(), 3, false),
                new PerkRow("perk.baseverse.body.strength", "perk.baseverse.body.strength.desc", perks.strengthRank(), 3, false),
                new PerkRow("perk.baseverse.body.health", "perk.baseverse.body.health.desc", perks.healthRank(), 3, false),
                new PerkRow("perk.baseverse.body.mining", "perk.baseverse.body.mining.desc", perks.miningRank(), 3, false),
                new PerkRow("perk.baseverse.body.dash", "perk.baseverse.body.dash.desc", perks.dashUnlocked() ? 1 : 0, 1, true)
        );

        int y = top + 68;
        for (PerkRow row : rows) {
            g.fill(left + 10, y, left + GUI_W - 10, y + 26, 0xAA131722);
            g.renderOutline(left + 10, y, GUI_W - 20, 26, row.isActive() ? 0xFF991B1B : 0xFF282E42);

            Component name = Component.translatable(row.nameKey(), row.rank(), row.maxRank());
            int nameColor = row.isActive() ? 0xFFF59E0B : (row.rank() > 0 ? 0xFFFCA5A5 : 0xFFE2E8F0);
            g.drawString(this.font, name, left + 16, y + 4, nameColor, true);

            Component desc = Component.translatable(row.descKey());
            g.drawString(this.font, desc, left + 16, y + 15, 0xFF94A3B8, false);
            y += 30;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record PerkRow(String nameKey, String descKey, int rank, int maxRank, boolean isActive) {
    }
}
