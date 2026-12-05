package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.network.SymmetryPayloads.RuleEntry;
import com.arcanihil.baseverse.network.SymmetryPayloads.UpdateGameRulePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Paginated GUI screen allowing players to toggle/adjust GameRules from the Symmetry block.
 */
public class SymmetryScreen extends Screen {
    private static final int RULES_PER_PAGE = 8;
    private final List<RuleEntry> rules;
    private int page = 0;

    public SymmetryScreen(List<RuleEntry> rules) {
        super(Component.translatable("gui.baseverse.symmetry.title"));
        this.rules = new ArrayList<>(rules);
    }

    @Override
    protected void init() {
        clearWidgets();
        int totalPages = Math.max(1, (rules.size() + RULES_PER_PAGE - 1) / RULES_PER_PAGE);
        page = Math.max(0, Math.min(page, totalPages - 1));

        int startIdx = page * RULES_PER_PAGE;
        int endIdx = Math.min(rules.size(), startIdx + RULES_PER_PAGE);
        int centerX = width / 2;
        int startY = 40;

        for (int i = startIdx; i < endIdx; i++) {
            final int index = i;
            RuleEntry entry = rules.get(index);
            int rowY = startY + (i - startIdx) * 24;

            if (entry.isBoolean()) {
                Component label = Component.literal(entry.boolValue() ? "ON" : "OFF")
                        .withStyle(entry.boolValue() ? ChatFormatting.GREEN : ChatFormatting.RED);
                addRenderableWidget(Button.builder(label, btn -> {
                    RuleEntry updated = new RuleEntry(entry.name(), true, !entry.boolValue(), 0);
                    rules.set(index, updated);
                    PacketDistributor.sendToServer(new UpdateGameRulePayload(updated));
                    init();
                }).bounds(centerX + 55, rowY, 60, 20).build());
            } else {
                addRenderableWidget(Button.builder(Component.literal("-1"), btn -> updateIntRule(index, entry, -1))
                        .bounds(centerX + 35, rowY, 26, 20).build());
                addRenderableWidget(Button.builder(Component.literal(String.valueOf(entry.intValue())), btn -> {})
                        .bounds(centerX + 63, rowY, 34, 20).build());
                addRenderableWidget(Button.builder(Component.literal("+1"), btn -> updateIntRule(index, entry, 1))
                        .bounds(centerX + 99, rowY, 26, 20).build());
            }
        }

        int navY = startY + RULES_PER_PAGE * 24 + 8;
        addRenderableWidget(Button.builder(Component.literal("<"), btn -> {
            if (page > 0) {
                page--;
                init();
            }
        }).bounds(centerX - 100, navY, 30, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> onClose())
                .bounds(centerX - 50, navY, 100, 20).build());

        addRenderableWidget(Button.builder(Component.literal(">"), btn -> {
            if (page < totalPages - 1) {
                page++;
                init();
            }
        }).bounds(centerX + 70, navY, 30, 20).build());
    }

    private void updateIntRule(int index, RuleEntry entry, int delta) {
        int nextVal = Math.max(0, entry.intValue() + delta);
        RuleEntry updated = new RuleEntry(entry.name(), false, false, nextVal);
        rules.set(index, updated);
        PacketDistributor.sendToServer(new UpdateGameRulePayload(updated));
        init();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = width / 2;
        int totalPages = Math.max(1, (rules.size() + RULES_PER_PAGE - 1) / RULES_PER_PAGE);

        graphics.drawCenteredString(font, title, centerX, 14, 0xC89EFF);
        graphics.drawCenteredString(font, Component.literal((page + 1) + " / " + totalPages), centerX, 26, 0xAAAAAA);

        int startIdx = page * RULES_PER_PAGE;
        int endIdx = Math.min(rules.size(), startIdx + RULES_PER_PAGE);
        for (int i = startIdx; i < endIdx; i++) {
            int rowY = 40 + (i - startIdx) * 24 + 6;
            graphics.drawString(font, rules.get(i).name(), centerX - 150, rowY, 0xFFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
