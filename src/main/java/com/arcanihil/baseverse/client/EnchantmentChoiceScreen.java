package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.magic.EnchantmentOdds;
import com.arcanihil.baseverse.network.LifeStatsPayloads.ApplyChosenEnchantmentPayload;
import com.arcanihil.baseverse.network.LifeStatsPayloads.EnchantmentOption;
import com.arcanihil.baseverse.network.LifeStatsPayloads.OpenEnchantmentChoicePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fantasy-sci-fi GUI opened after concentrating on the Magic Table with Mindful Casting unlocked.
 * Lets the player pick any enchantment and level, displaying the live book-loss probability.
 */
public class EnchantmentChoiceScreen extends Screen {
    private static final int GUI_W = 310;
    private static final int GUI_H = 226;
    private static final int LIST_ROW_H = 18;
    private static final int VISIBLE_ROWS = 7;

    private final BlockPos tablePos;
    private final int magicLevel;
    private final List<EnchantmentOption> allOptions;
    private List<EnchantmentOption> filteredOptions;

    private int left;
    private int top;
    private int scrollOffset = 0;
    private int selectedIndex = 0;
    private int chosenLevel = 1;

    private EditBox searchBox;
    private Button levelDownBtn;
    private Button levelUpBtn;
    private Button applyBtn;

    public EnchantmentChoiceScreen(BlockPos tablePos, int magicLevel, List<EnchantmentOption> options) {
        super(Component.translatable("screen.baseverse.enchant_choice.title"));
        this.tablePos = tablePos;
        this.magicLevel = magicLevel;
        this.allOptions = options;
        this.filteredOptions = new ArrayList<>(options);
    }

    public static void handleOpen(OpenEnchantmentChoicePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.setScreen(new EnchantmentChoiceScreen(payload.tablePos(), payload.magicLevel(), payload.options()));
            }
        });
    }

    @Override
    protected void init() {
        this.left = (this.width - GUI_W) / 2;
        this.top = (this.height - GUI_H) / 2;

        this.searchBox = new EditBox(this.font, left + 12, top + 26, GUI_W - 24, 16,
                Component.translatable("screen.baseverse.enchant_choice.search"));
        this.searchBox.setHint(Component.translatable("screen.baseverse.enchant_choice.search"));
        this.searchBox.setResponder(this::applyFilter);
        this.addRenderableWidget(this.searchBox);

        this.levelDownBtn = this.addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            if (chosenLevel > 1) {
                chosenLevel--;
                updateButtons();
            }
        }).bounds(left + 12, top + 194, 20, 18).build());

        this.levelUpBtn = this.addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            EnchantmentOption opt = getSelectedOption();
            if (opt != null && chosenLevel < opt.maxLevel()) {
                chosenLevel++;
                updateButtons();
            }
        }).bounds(left + 84, top + 194, 20, 18).build());

        this.applyBtn = this.addRenderableWidget(Button.builder(Component.translatable("screen.baseverse.enchant_choice.apply"), b -> {
            EnchantmentOption opt = getSelectedOption();
            if (opt != null) {
                PacketDistributor.sendToServer(new ApplyChosenEnchantmentPayload(tablePos, opt.id(), chosenLevel));
                this.onClose();
            }
        }).bounds(left + GUI_W - 102, top + 194, 90, 18).build());

        updateButtons();
    }

    private void applyFilter(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            this.filteredOptions = new ArrayList<>(allOptions);
        } else {
            this.filteredOptions = allOptions.stream()
                    .filter(opt -> opt.name().getString().toLowerCase(Locale.ROOT).contains(q))
                    .toList();
        }
        this.scrollOffset = 0;
        this.selectedIndex = 0;
        this.chosenLevel = 1;
        updateButtons();
    }

    private EnchantmentOption getSelectedOption() {
        if (filteredOptions.isEmpty() || selectedIndex < 0 || selectedIndex >= filteredOptions.size()) {
            return null;
        }
        return filteredOptions.get(selectedIndex);
    }

    private void updateButtons() {
        EnchantmentOption opt = getSelectedOption();
        if (opt == null) {
            levelDownBtn.active = false;
            levelUpBtn.active = false;
            applyBtn.active = false;
            return;
        }
        chosenLevel = Math.max(1, Math.min(opt.maxLevel(), chosenLevel));
        levelDownBtn.active = chosenLevel > 1;
        levelUpBtn.active = chosenLevel < opt.maxLevel();
        applyBtn.active = true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);

        g.fillGradient(left, top, left + GUI_W, top + GUI_H, 0xF0070914, 0xF0110B22);
        g.renderOutline(left - 1, top - 1, GUI_W + 2, GUI_H + 2, 0xFF040508);
        g.renderOutline(left, top, GUI_W, GUI_H, 0xFF5B21B6);

        g.fillGradient(left + 1, top + 1, left + GUI_W - 1, top + 20, 0xDD1E1338, 0xDD0F172A);
        g.fill(left + 1, top + 20, left + GUI_W - 1, top + 21, 0xFFA855F7);
        g.drawString(this.font, this.title, left + 12, top + 6, 0xFFE9D5FF, true);

        // List viewport
        int lx = left + 12;
        int ly = top + 48;
        int lw = GUI_W - 24;
        int lh = VISIBLE_ROWS * LIST_ROW_H;
        g.fill(lx, ly, lx + lw, ly + lh, 0xCC060812);
        g.renderOutline(lx - 1, ly - 1, lw + 2, lh + 2, 0xFF2E2652);

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= filteredOptions.size()) {
                break;
            }
            EnchantmentOption opt = filteredOptions.get(idx);
            int ry = ly + i * LIST_ROW_H;
            boolean selected = (idx == selectedIndex);
            boolean hovered = mouseX >= lx && mouseX <= lx + lw && mouseY >= ry && mouseY < ry + LIST_ROW_H;

            if (selected) {
                g.fill(lx + 1, ry + 1, lx + lw - 1, ry + LIST_ROW_H - 1, 0xAA4C1D95);
            } else if (hovered) {
                g.fill(lx + 1, ry + 1, lx + lw - 1, ry + LIST_ROW_H - 1, 0x552E1065);
            }

            g.drawString(this.font, opt.name(), lx + 6, ry + 5, selected ? 0xFFF3E8FF : 0xFFCBD5E1, true);

            Component rarity = getRarityLabel(opt.weight());
            int rw = this.font.width(rarity);
            g.drawString(this.font, rarity, lx + lw - rw - 6, ry + 5, getRarityColor(opt.weight()), false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        EnchantmentOption opt = getSelectedOption();
        if (opt != null) {
            Component lvlLabel = Component.translatable("screen.baseverse.enchant_choice.level", chosenLevel, opt.maxLevel());
            g.drawString(this.font, lvlLabel, left + 36, top + 199, 0xFFE2E8F0, true);

            float chance = EnchantmentOdds.calculateChosenStripChance(magicLevel, opt.weight(), chosenLevel);
            int pct = Math.round(chance * 100.0F);
            int riskColor = pct <= 30 ? 0xFF4ADE80 : (pct <= 60 ? 0xFFFBBF24 : 0xFFF87171);
            Component riskText = Component.translatable("screen.baseverse.enchant_choice.loss_chance", pct);
            g.drawString(this.font, riskText, left + 12, top + 180, riskColor, true);
        }
    }

    private Component getRarityLabel(int weight) {
        if (weight >= 8) {
            return Component.translatable("screen.baseverse.rarity.common");
        }
        if (weight >= 4) {
            return Component.translatable("screen.baseverse.rarity.uncommon");
        }
        if (weight >= 2) {
            return Component.translatable("screen.baseverse.rarity.rare");
        }
        return Component.translatable("screen.baseverse.rarity.very_rare");
    }

    private int getRarityColor(int weight) {
        if (weight >= 8) {
            return 0xFF94A3B8;
        }
        if (weight >= 4) {
            return 0xFF38BDF8;
        }
        if (weight >= 2) {
            return 0xFFC084FC;
        }
        return 0xFFFBBF24;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        int lx = left + 12;
        int ly = top + 48;
        int lw = GUI_W - 24;
        int lh = VISIBLE_ROWS * LIST_ROW_H;
        if (button == 0 && mouseX >= lx && mouseX <= lx + lw && mouseY >= ly && mouseY < ly + lh) {
            int row = (int) ((mouseY - ly) / LIST_ROW_H);
            int idx = scrollOffset + row;
            if (idx >= 0 && idx < filteredOptions.size()) {
                selectedIndex = idx;
                chosenLevel = 1;
                updateButtons();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, filteredOptions.size() - VISIBLE_ROWS);
        if (scrollY < 0) {
            scrollOffset = Math.min(maxScroll, scrollOffset + 1);
            return true;
        }
        if (scrollY > 0) {
            scrollOffset = Math.max(0, scrollOffset - 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
