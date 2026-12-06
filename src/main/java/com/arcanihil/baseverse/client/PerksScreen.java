package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.network.LifeStatsPayloads.UpgradeBodyPerkPayload;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsData.AspectStat;
import com.arcanihil.baseverse.stats.LifeStatsData.SkillTreeData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Pannable Skill Tree GUI opened via [P] with separate trees for Body, Magical Essence, Soul, and Mind.
 */
public class PerksScreen extends Screen {
    private static final int GUI_W = 352;
    private static final int GUI_H = 236;
    private static final int NODE_SIZE = 24;

    private enum Tab {
        BODY, MAGIC, SOUL, MIND
    }

    private Tab activeTab = Tab.BODY;
    private int left;
    private int top;
    private double panX = 0.0;
    private double panY = 0.0;
    private boolean dragging = false;

    public PerksScreen() {
        super(Component.translatable("screen.baseverse.perks.title"));
    }

    @Override
    protected void init() {
        this.left = (this.width - GUI_W) / 2;
        this.top = (this.height - GUI_H) / 2;
        rebuildTabs();
    }

    private void rebuildTabs() {
        this.clearWidgets();

        int tabW = 78;
        int tabY = top + 24;
        int tabStartX = left + 10;
        addTabButton(tabStartX, tabY, tabW, Tab.BODY, "hud.baseverse.stat.body");
        addTabButton(tabStartX + 80, tabY, tabW, Tab.MAGIC, "hud.baseverse.stat.magic");
        addTabButton(tabStartX + 160, tabY, tabW, Tab.SOUL, "hud.baseverse.stat.soul");
        addTabButton(tabStartX + 240, tabY, tabW, Tab.MIND, "hud.baseverse.stat.mind");

        // Reset camera button
        this.addRenderableWidget(Button.builder(Component.translatable("screen.baseverse.perks.center"), b -> {
            this.panX = 0.0;
            this.panY = 0.0;
        }).bounds(left + GUI_W - 60, top + 45, 50, 14).build());
    }

    private void addTabButton(int x, int y, int w, Tab tab, String key) {
        Button btn = Button.builder(Component.translatable(key), b -> {
            this.activeTab = tab;
            this.panX = 0.0;
            this.panY = 0.0;
            rebuildTabs();
        }).bounds(x, y, w, 17).build();
        btn.active = (this.activeTab != tab);
        this.addRenderableWidget(btn);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);

        // Outer frame
        g.fill(left, top, left + GUI_W, top + GUI_H, 0xEC090B11);
        g.renderOutline(left - 1, top - 1, GUI_W + 2, GUI_H + 2, 0xFF040508);
        g.renderOutline(left, top, GUI_W, GUI_H, 0xFF333952);

        // Header bar
        g.fill(left + 1, top + 1, left + GUI_W - 1, top + 20, 0xCC151824);
        g.drawString(this.font, this.title, left + 10, top + 6, 0xFFF3E8FF, true);

        LifeStatsData data = LifeStatsHudOverlay.getClientData();
        Component ptsText = Component.translatable("screen.baseverse.perks.points", data.skillPoints());
        int ptsX = left + GUI_W - 10 - this.font.width(ptsText);
        g.drawString(this.font, ptsText, ptsX, top + 6, data.skillPoints() > 0 ? 0xFFFBBF24 : 0xFF94A3B8, true);

        super.render(g, mouseX, mouseY, partialTick);

        AspectStat stat = getActiveStat(data);
        float maxLimit = getActiveMaxLimit(data);
        int accent = getActiveAccent();

        // Aspect info line
        Component statusText = stat.unlocked()
                ? Component.translatable("screen.baseverse.perks.aspect_status",
                        stat.level(), stat.xp(), stat.requiredXp(), Math.round(maxLimit))
                : Component.translatable("screen.baseverse.perks.locked_aspect");
        g.drawString(this.font, statusText, left + 10, top + 48, stat.unlocked() ? accent : 0xFF71717A, true);

        // Tree viewport
        int vx = left + 10;
        int vy = top + 62;
        int vw = GUI_W - 20;
        int vh = GUI_H - 72;

        g.fill(vx, vy, vx + vw, vy + vh, 0xFF06080E);
        g.renderOutline(vx - 1, vy - 1, vw + 2, vh + 2, 0xFF252B3D);

        g.enableScissor(vx, vy, vx + vw, vy + vh);

        // Subtle panning grid
        int gridStep = 18;
        int offsetX = ((int) panX % gridStep + gridStep) % gridStep;
        int offsetY = ((int) panY % gridStep + gridStep) % gridStep;
        for (int gx = vx + offsetX; gx < vx + vw; gx += gridStep) {
            g.fill(gx, vy, gx + 1, vy + vh, 0x18FFFFFF);
        }
        for (int gy = vy + offsetY; gy < vy + vh; gy += gridStep) {
            g.fill(vx, gy, vx + vw, gy + 1, 0x18FFFFFF);
        }

        int originX = vx + vw / 2 + (int) panX;
        int originY = vy + vh / 2 + (int) panY;

        List<TreeNode> nodes = buildNodes(data);

        // Draw parent-child connectors
        for (TreeNode node : nodes) {
            if (node.parentId() == null) {
                continue;
            }
            TreeNode parent = findNode(nodes, node.parentId());
            if (parent == null) {
                continue;
            }
            int x1 = originX + parent.x();
            int y1 = originY + parent.y();
            int x2 = originX + node.x();
            int y2 = originY + node.y();
            int lineColor = node.rank() > 0 ? accent : (parent.rank() > 0 && !node.placeholder() ? 0xFF64748B : 0xFF272C3D);
            drawSteppedLine(g, x1, y1, x2, y2, lineColor);
        }

        // Draw nodes
        TreeNode hovered = null;
        for (TreeNode node : nodes) {
            int nx = originX + node.x() - NODE_SIZE / 2;
            int ny = originY + node.y() - NODE_SIZE / 2;
            boolean isHovered = mouseX >= vx && mouseX <= vx + vw && mouseY >= vy && mouseY <= vy + vh
                    && mouseX >= nx && mouseX <= nx + NODE_SIZE && mouseY >= ny && mouseY <= ny + NODE_SIZE;
            if (isHovered) {
                hovered = node;
            }

            boolean canBuy = canPurchase(node, stat, data.skillPoints());
            int bg = node.placeholder() ? 0xFF0E1118 : (node.rank() > 0 ? 0xFF1A1F2E : 0xFF11141E);
            int border;
            if (node.placeholder()) {
                border = 0xFF252A38;
            } else if (node.rank() >= node.maxRank()) {
                border = 0xFFFBBF24;
            } else if (node.rank() > 0) {
                border = accent;
            } else if (canBuy) {
                border = isHovered ? 0xFFFFFFFF : 0xFF4ADE80;
            } else {
                border = isHovered ? 0xFF64748B : 0xFF333952;
            }

            g.fill(nx, ny, nx + NODE_SIZE, ny + NODE_SIZE, bg);
            g.renderOutline(nx, ny, NODE_SIZE, NODE_SIZE, border);
            drawNodeGlyph(g, nx, ny, node, accent);

            if (!node.placeholder()) {
                String badge = node.rank() + "/" + node.maxRank();
                int bw = this.font.width(badge);
                g.drawString(this.font, badge, nx + NODE_SIZE - bw - 1, ny + NODE_SIZE - 8,
                        node.rank() >= node.maxRank() ? 0xFFFBBF24 : 0xFFCBD5E1, true);
            }
        }

        g.disableScissor();

        if (hovered != null) {
            renderNodeTooltip(g, hovered, stat, data.skillPoints(), mouseX, mouseY);
        }
    }

    private void drawSteppedLine(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        int midY = (y1 + y2) / 2;
        drawSegment(g, x1, y1, x1, midY, color);
        drawSegment(g, x1, midY, x2, midY, color);
        drawSegment(g, x2, midY, x2, y2, color);
    }

    private void drawSegment(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        g.fill(minX - 1, minY - 1, maxX + 1, maxY + 1, color);
    }

    private void drawNodeGlyph(GuiGraphics g, int nx, int ny, TreeNode node, int accent) {
        int cx = nx + NODE_SIZE / 2;
        int cy = ny + NODE_SIZE / 2 - 2;
        int color = node.placeholder() ? 0xFF475569 : (node.rank() > 0 ? accent : 0xFF94A3B8);

        if (node.placeholder()) {
            g.drawString(this.font, "?", cx - 2, cy - 3, color, false);
            return;
        }
        if (node.id().endsWith("_limit")) {
            g.drawString(this.font, "+%", cx - 6, cy - 3, color, true);
        } else if (node.id().equals("body_dash")) {
            g.drawString(this.font, ">>", cx - 5, cy - 3, color, true);
        } else if (node.id().equals("body_strength")) {
            g.fill(cx - 1, cy - 5, cx + 1, cy + 4, color);
            g.fill(cx - 3, cy + 1, cx + 3, cy + 2, color);
        } else if (node.id().equals("body_health")) {
            g.fill(cx - 4, cy - 2, cx - 1, cy + 1, color);
            g.fill(cx + 1, cy - 2, cx + 4, cy + 1, color);
            g.fill(cx - 3, cy, cx + 3, cy + 3, color);
            g.fill(cx - 1, cy + 3, cx + 1, cy + 5, color);
        } else if (node.id().equals("body_mining")) {
            g.fill(cx - 4, cy - 4, cx + 4, cy - 2, color);
            g.fill(cx - 1, cy - 2, cx + 1, cy + 5, color);
        } else {
            g.fill(cx - 3, cy - 3, cx + 3, cy + 3, color);
        }
    }

    private void renderNodeTooltip(GuiGraphics g, TreeNode node, AspectStat stat, int points, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        if (node.placeholder()) {
            lines.add(Component.translatable("perk.baseverse.placeholder.name"));
            lines.add(Component.translatable("perk.baseverse.placeholder.desc"));
        } else {
            lines.add(Component.translatable(node.nameKey(), node.rank(), node.maxRank()));
            lines.add(Component.translatable(node.descKey()));
            if (node.rank() >= node.maxRank()) {
                lines.add(Component.translatable("screen.baseverse.perks.tooltip.maxed"));
            } else if (!stat.unlocked()) {
                lines.add(Component.translatable("screen.baseverse.perks.locked_aspect"));
            } else if (!node.parentUnlocked()) {
                lines.add(Component.translatable("screen.baseverse.perks.tooltip.need_parent"));
            } else if (points <= 0) {
                lines.add(Component.translatable("screen.baseverse.perks.tooltip.no_points"));
            } else {
                lines.add(Component.translatable("screen.baseverse.perks.tooltip.click_buy"));
            }
        }
        g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        int vx = left + 10;
        int vy = top + 62;
        int vw = GUI_W - 20;
        int vh = GUI_H - 72;

        if (button == 0 && mouseX >= vx && mouseX <= vx + vw && mouseY >= vy && mouseY <= vy + vh) {
            LifeStatsData data = LifeStatsHudOverlay.getClientData();
            AspectStat stat = getActiveStat(data);
            int originX = vx + vw / 2 + (int) panX;
            int originY = vy + vh / 2 + (int) panY;

            for (TreeNode node : buildNodes(data)) {
                int nx = originX + node.x() - NODE_SIZE / 2;
                int ny = originY + node.y() - NODE_SIZE / 2;
                if (mouseX >= nx && mouseX <= nx + NODE_SIZE && mouseY >= ny && mouseY <= ny + NODE_SIZE) {
                    if (canPurchase(node, stat, data.skillPoints())) {
                        PacketDistributor.sendToServer(new UpgradeBodyPerkPayload(node.id()));
                        if (this.minecraft != null) {
                            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                        }
                    }
                    return true;
                }
            }
            this.dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.dragging = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging && button == 0) {
            this.panX = Math.max(-180.0, Math.min(180.0, this.panX + dragX));
            this.panY = Math.max(-140.0, Math.min(140.0, this.panY + dragY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private boolean canPurchase(TreeNode node, AspectStat stat, int points) {
        return !node.placeholder()
                && stat.unlocked()
                && node.parentUnlocked()
                && node.rank() < node.maxRank()
                && points > 0;
    }

    private List<TreeNode> buildNodes(LifeStatsData data) {
        SkillTreeData t = data.tree();
        return switch (activeTab) {
            case BODY -> List.of(
                    new TreeNode("body_limit", null, 0, -50, "perk.baseverse.body.limit", "perk.baseverse.limit.desc", t.bodyLimit() ? 1 : 0, 1, true, false),
                    new TreeNode("body_stamina", "body_limit", -85, 5, "perk.baseverse.body.stamina", "perk.baseverse.body.stamina.desc", t.bodyStamina(), 3, t.bodyLimit(), false),
                    new TreeNode("body_dash", "body_stamina", -85, 62, "perk.baseverse.body.dash", "perk.baseverse.body.dash.desc", t.bodyDash() ? 1 : 0, 1, t.bodyStamina() > 0, false),
                    new TreeNode("body_health", "body_limit", 0, 5, "perk.baseverse.body.health", "perk.baseverse.body.health.desc", t.bodyHealth(), 3, t.bodyLimit(), false),
                    new TreeNode("body_strength", "body_health", 0, 62, "perk.baseverse.body.strength", "perk.baseverse.body.strength.desc", t.bodyStrength(), 3, t.bodyHealth() > 0, false),
                    new TreeNode("body_mining", "body_limit", 85, 5, "perk.baseverse.body.mining", "perk.baseverse.body.mining.desc", t.bodyMining(), 3, t.bodyLimit(), false),
                    new TreeNode("body_future", "body_mining", 85, 62, "", "", 0, 1, false, true)
            );
            case MAGIC -> List.of(
                    new TreeNode("magic_limit", null, 0, -45, "perk.baseverse.magic.limit", "perk.baseverse.limit.desc", t.magicLimit() ? 1 : 0, 1, true, false),
                    new TreeNode("magic_future_1", "magic_limit", -70, 20, "", "", 0, 1, false, true),
                    new TreeNode("magic_future_2", "magic_limit", 0, 25, "", "", 0, 1, false, true),
                    new TreeNode("magic_future_3", "magic_limit", 70, 20, "", "", 0, 1, false, true)
            );
            case SOUL -> List.of(
                    new TreeNode("soul_limit", null, 0, -45, "perk.baseverse.soul.limit", "perk.baseverse.limit.desc", t.soulLimit() ? 1 : 0, 1, true, false),
                    new TreeNode("soul_future_1", "soul_limit", -55, 22, "", "", 0, 1, false, true),
                    new TreeNode("soul_future_2", "soul_limit", 55, 22, "", "", 0, 1, false, true)
            );
            case MIND -> List.of(
                    new TreeNode("mind_limit", null, 0, -45, "perk.baseverse.mind.limit", "perk.baseverse.limit.desc", t.mindLimit() ? 1 : 0, 1, true, false),
                    new TreeNode("mind_future_1", "mind_limit", -55, 22, "", "", 0, 1, false, true),
                    new TreeNode("mind_future_2", "mind_limit", 55, 22, "", "", 0, 1, false, true)
            );
        };
    }

    private TreeNode findNode(List<TreeNode> nodes, String id) {
        for (TreeNode n : nodes) {
            if (n.id().equals(id)) {
                return n;
            }
        }
        return null;
    }

    private AspectStat getActiveStat(LifeStatsData data) {
        return switch (activeTab) {
            case BODY -> data.body();
            case MAGIC -> data.magic();
            case SOUL -> data.soul();
            case MIND -> data.mind();
        };
    }

    private float getActiveMaxLimit(LifeStatsData data) {
        return switch (activeTab) {
            case BODY -> data.bodyMaxExhaustion();
            case MAGIC -> data.magicMaxExhaustion();
            case SOUL -> data.soulMaxExhaustion();
            case MIND -> data.mindMaxExhaustion();
        };
    }

    private int getActiveAccent() {
        return switch (activeTab) {
            case BODY -> 0xFFEF4444;
            case MAGIC -> 0xFFA855F7;
            case SOUL -> 0xFF38BDF8;
            case MIND -> 0xFFF59E0B;
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record TreeNode(
            String id,
            String parentId,
            int x,
            int y,
            String nameKey,
            String descKey,
            int rank,
            int maxRank,
            boolean parentUnlocked,
            boolean placeholder
    ) {
    }
}
