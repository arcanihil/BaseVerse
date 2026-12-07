package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.magic.high.HighMagicCircleCatalog;
import com.arcanihil.baseverse.magic.high.HighMagicCircleCatalog.CircleEntry;
import com.arcanihil.baseverse.network.HighMagicPayloads.OpenCircleGuiPayload;
import com.arcanihil.baseverse.network.HighMagicPayloads.StartCircleCraftPayload;
import com.arcanihil.baseverse.stats.LifeStatsData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Searchable GUI for High Magic Circles (Tiers I-IV) to conjure vanilla items with Caster's Mark.
 */
public class HighMagicCircleScreen extends Screen {
    private static final int GUI_W = 328;
    private static final int GUI_H = 236;
    private static final int ROW_H = 22;
    private static final int VISIBLE_ROWS = 6;

    private final BlockPos pos;
    private final int tier;
    private final ItemStack targetItem;
    private final int progress;
    private final int totalTime;
    private final boolean crafting;
    private final List<CircleEntry> allEntries;
    private List<CircleEntry> filteredEntries;

    private int left;
    private int top;
    private int scrollOffset = 0;
    private int selectedIdx = 0;
    private EditBox searchBox;
    private Button craftBtn;

    public HighMagicCircleScreen(BlockPos pos, int tier, ItemStack targetItem, int progress, int totalTime, boolean crafting) {
        super(Component.translatable("screen.baseverse.circle.title", tier, tier * 2));
        this.pos = pos;
        this.tier = tier;
        this.targetItem = targetItem;
        this.progress = progress;
        this.totalTime = Math.max(1, totalTime);
        this.crafting = crafting;
        LifeStatsData clientData = LifeStatsHudOverlay.getClientData();
        this.allEntries = HighMagicCircleCatalog.entriesForTier(tier).stream()
                .filter(e -> clientData.hasHeldItem(e.itemId()))
                .toList();
        this.filteredEntries = new ArrayList<>(this.allEntries);
    }

    public static void handleOpen(OpenCircleGuiPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.setScreen(new HighMagicCircleScreen(
                        payload.pos(),
                        payload.tier(),
                        payload.targetItem(),
                        payload.progress(),
                        payload.totalTime(),
                        payload.crafting()
                ));
            }
        });
    }

    @Override
    protected void init() {
        this.left = (this.width - GUI_W) / 2;
        this.top = (this.height - GUI_H) / 2;

        if (!crafting) {
            this.searchBox = new EditBox(this.font, left + 12, top + 26, GUI_W - 24, 16,
                    Component.translatable("screen.baseverse.circle.search"));
            this.searchBox.setHint(Component.translatable("screen.baseverse.circle.search"));
            this.searchBox.setResponder(this::applyFilter);
            this.addRenderableWidget(this.searchBox);

            this.craftBtn = this.addRenderableWidget(Button.builder(Component.translatable("screen.baseverse.circle.conjure"), b -> {
                if (selectedIdx >= 0 && selectedIdx < filteredEntries.size()) {
                    CircleEntry entry = filteredEntries.get(selectedIdx);
                    PacketDistributor.sendToServer(new StartCircleCraftPayload(pos, entry.itemId()));
                    this.onClose();
                }
            }).bounds(left + GUI_W - 112, top + 202, 100, 20).build());
            this.craftBtn.active = !filteredEntries.isEmpty();
        }
    }

    private void applyFilter(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            this.filteredEntries = new ArrayList<>(allEntries);
        } else {
            this.filteredEntries = allEntries.stream()
                    .filter(e -> e.createStack().getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))
                    .toList();
        }
        this.scrollOffset = 0;
        this.selectedIdx = 0;
        if (this.craftBtn != null) {
            this.craftBtn.active = !filteredEntries.isEmpty();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);

        g.fillGradient(left, top, left + GUI_W, top + GUI_H, 0xF0070914, 0xF0110B22);
        g.renderOutline(left - 1, top - 1, GUI_W + 2, GUI_H + 2, 0xFF04050A);
        g.renderOutline(left, top, GUI_W, GUI_H, 0xFFE2E8F0);

        g.fillGradient(left + 1, top + 1, left + GUI_W - 1, top + 20, 0xDD1A1730, 0xDD0F172A);
        g.fill(left + 1, top + 20, left + GUI_W - 1, top + 21, 0xFFE2E8F0);
        g.drawString(this.font, this.title, left + 12, top + 6, 0xFFF8FAFC, true);

        if (crafting) {
            renderCraftingView(g);
        } else {
            renderCatalogView(g, mouseX, mouseY);
        }
    }

    private void renderCraftingView(GuiGraphics g) {
        int cx = left + GUI_W / 2;
        int cy = top + 90;
        g.renderItem(targetItem, cx - 8, cy - 22);
        g.drawCenteredString(this.font, targetItem.getHoverName(), cx, cy + 4, 0xFFF8FAFC);

        int barW = 220;
        int bx = cx - barW / 2;
        int by = cy + 26;
        g.fill(bx, by, bx + barW, by + 10, 0xFF090B12);
        g.renderOutline(bx - 1, by - 1, barW + 2, 12, 0xFF64748B);
        float pct = Math.min(1.0F, progress / (float) totalTime);
        int fill = Math.round(pct * barW);
        if (fill > 0) {
            g.fill(bx, by, bx + fill, by + 10, 0xFFE2E8F0);
        }

        int remSec = Math.max(0, (totalTime - progress) / 20);
        Component timeText = Component.translatable("screen.baseverse.circle.remaining",
                String.format("%d:%02d", remSec / 60, remSec % 60), Math.round(pct * 100));
        g.drawCenteredString(this.font, timeText, cx, by + 18, 0xFFCBD5E1);
    }

    private void renderCatalogView(GuiGraphics g, int mouseX, int mouseY) {
        int lx = left + 12;
        int ly = top + 48;
        int lw = GUI_W - 24;
        int lh = VISIBLE_ROWS * ROW_H;

        g.fill(lx, ly, lx + lw, ly + lh, 0xCC060812);
        g.renderOutline(lx - 1, ly - 1, lw + 2, lh + 2, 0xFF334155);

        float factor = LifeStatsHudOverlay.getClientData().tree().schoolExhaustionFactor("high");
        if (filteredEntries.isEmpty()) {
            g.drawCenteredString(this.font, Component.translatable("screen.baseverse.circle.empty_held"),
                    lx + lw / 2, ly + lh / 2 - 4, 0xFF94A3B8);
        }
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= filteredEntries.size()) break;
            CircleEntry entry = filteredEntries.get(idx);
            int ry = ly + i * ROW_H;
            boolean sel = idx == selectedIdx;
            boolean hov = mouseX >= lx && mouseX <= lx + lw && mouseY >= ry && mouseY < ry + ROW_H;

            if (sel) {
                g.fill(lx + 1, ry + 1, lx + lw - 1, ry + ROW_H - 1, 0xAA3B2D66);
            } else if (hov) {
                g.fill(lx + 1, ry + 1, lx + lw - 1, ry + ROW_H - 1, 0x552E244D);
            }

            ItemStack stack = entry.createStack();
            g.renderItem(stack, lx + 6, ry + 3);
            Component name = entry.count() > 1
                    ? stack.getHoverName().copy().append(" x" + entry.count())
                    : stack.getHoverName();
            g.drawString(this.font, name, lx + 28, ry + 7, 0xFFF1F5F9, true);

            int costPct = Math.round(entry.exhaustionCost() * factor);
            Component costText = Component.translatable("screen.baseverse.circle.cost", costPct);
            int cw = this.font.width(costText);
            g.drawString(this.font, costText, lx + lw - cw - 8, ry + 7, costPct >= 80 ? 0xFFF87171 : 0xFFC084FC, false);
        }

        int totalSec = totalTime / 20;
        Component durText = Component.translatable("screen.baseverse.circle.duration",
                String.format("%d:%02d", totalSec / 60, totalSec % 60));
        g.drawString(this.font, durText, left + 12, top + 208, 0xFFCBD5E1, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (!crafting && button == 0) {
            int lx = left + 12;
            int ly = top + 48;
            int lw = GUI_W - 24;
            int lh = VISIBLE_ROWS * ROW_H;
            if (mouseX >= lx && mouseX <= lx + lw && mouseY >= ly && mouseY < ly + lh) {
                int row = (int) ((mouseY - ly) / ROW_H);
                int idx = scrollOffset + row;
                if (idx >= 0 && idx < filteredEntries.size()) {
                    selectedIdx = idx;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!crafting) {
            int maxScroll = Math.max(0, filteredEntries.size() - VISIBLE_ROWS);
            if (scrollY < 0) {
                scrollOffset = Math.min(maxScroll, scrollOffset + 3);
                return true;
            }
            if (scrollY > 0) {
                scrollOffset = Math.max(0, scrollOffset - 3);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
