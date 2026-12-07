package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.magic.high.NonVerbalMagicManager;
import com.arcanihil.baseverse.network.HighMagicPayloads.BindNumpadSpellPayload;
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
 * Fantasy-sci-fi pannable Skill Tree GUI opened via [P] with trees for Body, Magic, Soul, and Mind.
 */
public class PerksScreen extends Screen {
    private static final int GUI_W = 368;
    private static final int GUI_H = 244;
    private static final int NODE_SIZE = 26;

    private enum Tab {
        BODY, MAGIC, SOUL, MIND, NONVERBAL
    }

    private Tab activeTab = Tab.BODY;
    private int left;
    private int top;
    private double panX = 0.0;
    private double panY = 0.0;
    private boolean dragging = false;
    private String selectedSpellId = "nv_high_fire";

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

        int tabW = 65;
        int tabY = top + 24;
        int tabStartX = left + 10;
        addTabButton(tabStartX, tabY, tabW, Tab.BODY, "hud.baseverse.stat.body");
        addTabButton(tabStartX + 67, tabY, tabW, Tab.MAGIC, "hud.baseverse.stat.magic");
        addTabButton(tabStartX + 134, tabY, tabW, Tab.SOUL, "hud.baseverse.stat.soul");
        addTabButton(tabStartX + 201, tabY, tabW, Tab.MIND, "hud.baseverse.stat.mind");
        addTabButton(tabStartX + 268, tabY, 80, Tab.NONVERBAL, "screen.baseverse.perks.numpad_tab");

        if (activeTab != Tab.NONVERBAL) {
            this.addRenderableWidget(Button.builder(Component.translatable("screen.baseverse.perks.center"), b -> {
                this.panX = 0.0;
                this.panY = 0.0;
            }).bounds(left + GUI_W - 60, top + 45, 50, 14).build());
        }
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
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);

        // Cosmic-arcane outer panel gradient & neon-runic frame
        g.fillGradient(left, top, left + GUI_W, top + GUI_H, 0xF0070914, 0xF0110B22);
        g.renderOutline(left - 1, top - 1, GUI_W + 2, GUI_H + 2, 0xFF04050A);
        g.renderOutline(left, top, GUI_W, GUI_H, 0xFF3B2D66);
        drawCornerCrystal(g, left, top, 1, 1);
        drawCornerCrystal(g, left + GUI_W - 1, top, -1, 1);
        drawCornerCrystal(g, left, top + GUI_H - 1, 1, -1);
        drawCornerCrystal(g, left + GUI_W - 1, top + GUI_H - 1, -1, -1);

        // Header bar with arcane glow
        g.fillGradient(left + 1, top + 1, left + GUI_W - 1, top + 20, 0xDD17132E, 0xDD0F172A);
        g.fill(left + 1, top + 20, left + GUI_W - 1, top + 21, 0xFF6D28D9);
        g.drawString(this.font, this.title, left + 12, top + 6, 0xFFE9D5FF, true);

        LifeStatsData data = LifeStatsHudOverlay.getClientData();
        AspectStat stat = getActiveStat(data);
        Component ptsText = Component.translatable("screen.baseverse.perks.points", stat.points());
        int ptsX = left + GUI_W - 12 - this.font.width(ptsText);
        g.drawString(this.font, ptsText, ptsX, top + 6, stat.points() > 0 ? 0xFFFDE047 : 0xFF94A3B8, true);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        LifeStatsData data = LifeStatsHudOverlay.getClientData();
        AspectStat stat = getActiveStat(data);
        float maxLimit = getActiveMaxLimit(data);
        int accent = getActiveAccent();
        int glow = getActiveGlow();

        if (activeTab == Tab.NONVERBAL) {
            renderNonVerbalBinder(g, data, mouseX, mouseY);
            return;
        }

        Component statusText = stat.unlocked()
                ? Component.translatable("screen.baseverse.perks.aspect_status",
                        stat.level(), stat.xp(), stat.requiredXp(), Math.round(maxLimit))
                : Component.translatable("screen.baseverse.perks.locked_aspect");
        g.drawString(this.font, statusText, left + 12, top + 48, stat.unlocked() ? glow : 0xFF71717A, true);

        // Tree viewport
        int vx = left + 10;
        int vy = top + 62;
        int vw = GUI_W - 20;
        int vh = GUI_H - 72;

        g.fillGradient(vx, vy, vx + vw, vy + vh, 0xFF050711, 0xFF0C081B);
        g.renderOutline(vx - 1, vy - 1, vw + 2, vh + 2, 0xFF2E2652);

        g.enableScissor(vx, vy, vx + vw, vy + vh);

        // Starfield + arcane circuit grid
        drawStarfieldAndGrid(g, vx, vy, vw, vh, accent);

        int originX = vx + vw / 2 + (int) panX;
        int originY = vy + vh / 2 + (int) panY;

        List<TreeNode> nodes = buildNodes(data);

        // Draw glowing energy conduits between parent and child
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

            boolean activeConduit = node.rank() > 0;
            boolean readyConduit = parent.rank() > 0 && !node.placeholder();
            int coreColor = activeConduit ? glow : (readyConduit ? 0xFF64748B : 0xFF1E2438);
            int auraColor = activeConduit ? ((accent & 0x00FFFFFF) | 0x55000000) : (readyConduit ? 0x3338BDF8 : 0x22000000);
            drawEnergyConduit(g, x1, y1, x2, y2, coreColor, auraColor);
        }

        // Draw nodes
        TreeNode hovered = null;
        long pulseTick = (System.currentTimeMillis() / 350L) % 2L;
        for (TreeNode node : nodes) {
            int nx = originX + node.x() - NODE_SIZE / 2;
            int ny = originY + node.y() - NODE_SIZE / 2;
            boolean isHovered = mouseX >= vx && mouseX <= vx + vw && mouseY >= vy && mouseY <= vy + vh
                    && mouseX >= nx && mouseX <= nx + NODE_SIZE && mouseY >= ny && mouseY <= ny + NODE_SIZE;
            if (isHovered) {
                hovered = node;
            }

            boolean canBuy = canPurchase(node, stat, stat.points());

            // Outer aura halo for unlocked or purchasable nodes
            if (node.rank() > 0 || canBuy) {
                int halo = node.rank() >= node.maxRank()
                        ? 0x44FBBF24
                        : (canBuy ? (pulseTick == 0 ? 0x5522D3EE : 0x3322D3EE) : ((accent & 0x00FFFFFF) | 0x40000000));
                g.fill(nx - 2, ny - 2, nx + NODE_SIZE + 2, ny + NODE_SIZE + 2, halo);
            }

            int bgTop = node.placeholder() ? 0xFF0C0F1A : (node.rank() > 0 ? 0xFF1D1836 : 0xFF101426);
            int bgBot = node.placeholder() ? 0xFF080A12 : (node.rank() > 0 ? 0xFF111827 : 0xFF090C18);
            int border;
            if (node.placeholder()) {
                border = 0xFF272D42;
            } else if (node.rank() >= node.maxRank()) {
                border = 0xFFFBBF24;
            } else if (node.rank() > 0) {
                border = glow;
            } else if (canBuy) {
                border = isHovered ? 0xFFFFFFFF : 0xFF22D3EE;
            } else {
                border = isHovered ? 0xFF64748B : 0xFF333B5C;
            }

            g.fillGradient(nx, ny, nx + NODE_SIZE, ny + NODE_SIZE, bgTop, bgBot);
            g.renderOutline(nx, ny, NODE_SIZE, NODE_SIZE, border);
            // Inner corner accents
            g.fill(nx + 1, ny + 1, nx + 3, ny + 2, border);
            g.fill(nx + NODE_SIZE - 3, ny + 1, nx + NODE_SIZE - 1, ny + 2, border);

            drawNodeGlyph(g, nx, ny, node, accent, glow);

            if (!node.placeholder()) {
                String badge = node.rank() + "/" + node.maxRank();
                int bw = this.font.width(badge);
                g.drawString(this.font, badge, nx + NODE_SIZE - bw - 1, ny + NODE_SIZE - 8,
                        node.rank() >= node.maxRank() ? 0xFFFDE047 : 0xFFCBD5E1, true);
            }
        }

        g.disableScissor();

        if (hovered != null) {
            renderNodeTooltip(g, hovered, stat, stat.points(), mouseX, mouseY);
        }
    }

    private void drawCornerCrystal(GuiGraphics g, int cx, int cy, int dx, int dy) {
        g.fill(cx, cy, cx + dx * 4, cy + dy * 2, 0xFF22D3EE);
        g.fill(cx, cy, cx + dx * 2, cy + dy * 4, 0xFFA855F7);
    }

    private void drawStarfieldAndGrid(GuiGraphics g, int vx, int vy, int vw, int vh, int accent) {
        int gridStep = 22;
        int offsetX = ((int) panX % gridStep + gridStep) % gridStep;
        int offsetY = ((int) panY % gridStep + gridStep) % gridStep;
        for (int gx = vx + offsetX; gx < vx + vw; gx += gridStep) {
            g.fill(gx, vy, gx + 1, vy + vh, 0x1438BDF8);
        }
        for (int gy = vy + offsetY; gy < vy + vh; gy += gridStep) {
            g.fill(vx, gy, vx + vw, gy + 1, 0x14A855F7);
        }

        long phase = System.currentTimeMillis() / 500L;
        for (int i = 0; i < 28; i++) {
            int sx = vx + Math.floorMod(i * 73 + (int) (panX * 0.25), vw - 4) + 2;
            int sy = vy + Math.floorMod(i * 41 + (int) (panY * 0.25), vh - 4) + 2;
            int starColor = ((i + phase) % 3 == 0) ? ((accent & 0x00FFFFFF) | 0x88000000) : 0x55E2E8F0;
            g.fill(sx, sy, sx + 1, sy + 1, starColor);
        }
    }

    private void drawEnergyConduit(GuiGraphics g, int x1, int y1, int x2, int y2, int coreColor, int auraColor) {
        int midY = (y1 + y2) / 2;
        drawConduitSeg(g, x1, y1, x1, midY, auraColor, 2);
        drawConduitSeg(g, x1, midY, x2, midY, auraColor, 2);
        drawConduitSeg(g, x2, midY, x2, y2, auraColor, 2);

        drawConduitSeg(g, x1, y1, x1, midY, coreColor, 1);
        drawConduitSeg(g, x1, midY, x2, midY, coreColor, 1);
        drawConduitSeg(g, x2, midY, x2, y2, coreColor, 1);
    }

    private void drawConduitSeg(GuiGraphics g, int x1, int y1, int x2, int y2, int color, int pad) {
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        g.fill(minX - pad, minY - pad, maxX + pad, maxY + pad, color);
    }

    private void drawNodeGlyph(GuiGraphics g, int nx, int ny, TreeNode node, int accent, int glow) {
        int cx = nx + NODE_SIZE / 2;
        int cy = ny + NODE_SIZE / 2 - 2;
        int color = node.placeholder() ? 0xFF475569 : (node.rank() > 0 ? glow : 0xFF94A3B8);

        if (node.placeholder()) {
            g.drawString(this.font, "?", cx - 2, cy - 3, color, false);
            return;
        }
        if (node.id().endsWith("_limit")) {
            g.drawString(this.font, "+%", cx - 6, cy - 3, color, true);
        } else if (node.id().endsWith("_res1") || node.id().endsWith("_res2") || node.id().endsWith("_res3")) {
            String bonus = "+" + node.id().charAt(node.id().length() - 1);
            g.drawString(this.font, bonus, cx - 6, cy - 3, color, true);
        } else if (node.id().equals("magic_mindful")) {
            g.drawString(this.font, "*", cx - 2, cy - 2, color, true);
            g.renderOutline(cx - 5, cy - 5, 10, 10, accent);
        } else if (node.id().startsWith("ms_")) {
            String glyph = switch (node.id().substring(node.id().lastIndexOf('_') + 1)) {
                case "low" -> "I";
                case "scholar" -> "II";
                case "core" -> "III";
                case "extreme" -> "IV";
                case "verbal" -> "В";
                case "nonverbal" -> "Н";
                case "circles" -> "К";
                case "rituals" -> "Р";
                case "invention" -> "И";
                case "cspeed" -> "С";
                default -> "?";
            };
            int gw = this.font.width(glyph);
            g.drawString(this.font, glyph, cx - gw / 2, cy - 3, color, true);
        } else if (node.id().equals("body_sprint")) {
            g.drawString(this.font, ">", cx - 2, cy - 3, color, true);
            g.fill(cx - 5, cy + 2, cx + 4, cy + 3, accent);
        } else if (node.id().equals("body_dash")) {
            g.drawString(this.font, ">>", cx - 5, cy - 3, color, true);
        } else if (node.id().equals("body_jump")) {
            g.fill(cx - 1, cy - 5, cx + 1, cy + 4, color);
            g.fill(cx - 3, cy - 3, cx + 3, cy - 1, color);
            g.fill(cx - 4, cy + 3, cx + 4, cy + 4, accent);
        } else if (node.id().equals("body_mining")) {
            g.fill(cx - 4, cy - 4, cx + 4, cy - 2, color);
            g.fill(cx - 1, cy - 2, cx + 1, cy + 5, color);
        } else if (node.id().equals("body_combat")) {
            g.fill(cx - 1, cy - 5, cx + 1, cy + 4, color);
            g.fill(cx - 3, cy + 1, cx + 3, cy + 2, color);
        } else if (node.id().equals("body_health")) {
            g.fill(cx - 4, cy - 2, cx - 1, cy + 1, color);
            g.fill(cx + 1, cy - 2, cx + 4, cy + 1, color);
            g.fill(cx - 3, cy, cx + 3, cy + 3, color);
            g.fill(cx - 1, cy + 3, cx + 1, cy + 5, color);
        } else if (node.id().equals("body_wind_step")) {
            g.drawString(this.font, "~>", cx - 5, cy - 3, color, true);
        } else if (node.id().equals("body_feather_landing")) {
            g.drawString(this.font, "v", cx - 2, cy - 3, color, true);
            g.fill(cx - 5, cy + 3, cx + 5, cy + 4, accent);
        } else if (node.id().equals("body_second_wind")) {
            g.drawString(this.font, "+R", cx - 5, cy - 3, color, true);
        } else if (node.id().equals("body_iron_skin")) {
            g.renderOutline(cx - 4, cy - 4, 8, 9, color);
            g.fill(cx - 2, cy - 2, cx + 2, cy + 2, accent);
        } else if (node.id().equals("body_titans_grip")) {
            g.drawString(this.font, "<>", cx - 5, cy - 3, color, true);
        } else if (node.id().equals("body_bloodlust")) {
            g.fill(cx - 1, cy - 4, cx + 1, cy + 4, color);
            g.fill(cx - 4, cy - 1, cx + 4, cy + 1, color);
        }
    }

    private void renderNodeTooltip(GuiGraphics g, TreeNode node, AspectStat stat, int points, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        if (node.placeholder()) {
            lines.add(Component.translatable("perk.baseverse.placeholder.name"));
            lines.add(Component.translatable("perk.baseverse.placeholder.desc"));
        } else {
            Component nameComp = node.argKey() != null
                    ? (node.arg2Key() != null
                        ? Component.translatable(node.nameKey(), Component.translatable(node.argKey()), Component.translatable(node.arg2Key()), node.rank(), node.maxRank())
                        : Component.translatable(node.nameKey(), Component.translatable(node.argKey()), node.rank(), node.maxRank()))
                    : Component.translatable(node.nameKey(), node.rank(), node.maxRank());
            lines.add(nameComp);
            if (node.id().endsWith("_res1") || node.id().endsWith("_res2") || node.id().endsWith("_res3")) {
                int tierNum = Character.getNumericValue(node.id().charAt(node.id().length() - 1));
                int bonus = switch (tierNum) {
                    case 1 -> 3;
                    case 2 -> 5;
                    case 3 -> 8;
                    default -> 3;
                };
                lines.add(Component.translatable(node.descKey(), String.valueOf(bonus)));
            } else {
                lines.add(node.argKey() != null
                        ? Component.translatable(node.descKey(), Component.translatable(node.argKey()))
                        : Component.translatable(node.descKey()));
            }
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
            if (activeTab == Tab.NONVERBAL) {
                return handleNonVerbalClick(data, vx, vy, mouseX, mouseY);
            }
            AspectStat stat = getActiveStat(data);
            int originX = vx + vw / 2 + (int) panX;
            int originY = vy + vh / 2 + (int) panY;

            for (TreeNode node : buildNodes(data)) {
                int nx = originX + node.x() - NODE_SIZE / 2;
                int ny = originY + node.y() - NODE_SIZE / 2;
                if (mouseX >= nx && mouseX <= nx + NODE_SIZE && mouseY >= ny && mouseY <= ny + NODE_SIZE) {
                    if (canPurchase(node, stat, stat.points())) {
                        PacketDistributor.sendToServer(new UpgradeBodyPerkPayload(node.id()));
                        if (this.minecraft != null) {
                            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.15F));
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
            this.panX = Math.max(-1050.0, Math.min(1050.0, this.panX + dragX));
            this.panY = Math.max(-480.0, Math.min(480.0, this.panY + dragY));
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
                    new TreeNode("body_limit", null, 0, -56, "perk.baseverse.body.limit", "perk.baseverse.limit.desc", null, null, t.bodyLimit() ? 1 : 0, 1, true, false),
                    // 4 main branches: Бег, Прыжок, Добыча, Бой
                    new TreeNode("body_sprint", "body_limit", -117, 2, "perk.baseverse.body.sprint", "perk.baseverse.body.sprint.desc", null, null, t.bodySprint(), 3, t.bodyLimit(), false),
                    new TreeNode("body_dash", "body_sprint", -117, 58, "perk.baseverse.body.dash", "perk.baseverse.body.dash.desc", null, null, t.bodyDash() ? 1 : 0, 1, t.bodySprint() > 0, false),
                    new TreeNode("body_wind_step", "body_dash", -117, 114, "perk.baseverse.body.wind_step", "perk.baseverse.body.wind_step.desc", null, null, t.bodyWindStep(), 2, t.bodyDash(), false),

                    new TreeNode("body_jump", "body_limit", -39, 2, "perk.baseverse.body.jump", "perk.baseverse.body.jump.desc", null, null, t.bodyJump(), 3, t.bodyLimit(), false),
                    new TreeNode("body_feather_landing", "body_jump", -39, 58, "perk.baseverse.body.feather_landing", "perk.baseverse.body.feather_landing.desc", null, null, t.bodyFeatherLanding(), 2, t.bodyJump() > 0, false),
                    new TreeNode("body_second_wind", "body_feather_landing", -39, 114, "perk.baseverse.body.second_wind", "perk.baseverse.body.second_wind.desc", null, null, t.bodySecondWind(), 1, t.bodyFeatherLanding() > 0, false),

                    new TreeNode("body_mining", "body_limit", 39, 2, "perk.baseverse.body.mining", "perk.baseverse.body.mining.desc", null, null, t.bodyMining(), 3, t.bodyLimit(), false),
                    new TreeNode("body_iron_skin", "body_mining", 39, 58, "perk.baseverse.body.iron_skin", "perk.baseverse.body.iron_skin.desc", null, null, t.bodyIronSkin(), 3, t.bodyMining() > 0, false),
                    new TreeNode("body_titans_grip", "body_iron_skin", 39, 114, "perk.baseverse.body.titans_grip", "perk.baseverse.body.titans_grip.desc", null, null, t.bodyTitansGrip(), 2, t.bodyIronSkin() > 0, false),

                    new TreeNode("body_combat", "body_limit", 117, 2, "perk.baseverse.body.combat", "perk.baseverse.body.combat.desc", null, null, t.bodyCombat(), 3, t.bodyLimit(), false),
                    new TreeNode("body_health", "body_combat", 117, 58, "perk.baseverse.body.health", "perk.baseverse.body.health.desc", null, null, t.bodyHealth(), 3, t.bodyCombat() > 0, false),
                    new TreeNode("body_bloodlust", "body_health", 117, 114, "perk.baseverse.body.bloodlust", "perk.baseverse.body.bloodlust.desc", null, null, t.bodyBloodlust(), 2, t.bodyHealth() > 0, false)
            );
            case MAGIC -> buildMagicNodes(t);
            case SOUL -> List.of(
                    new TreeNode("soul_limit", null, 0, -45, "perk.baseverse.soul.limit", "perk.baseverse.limit.desc", null, null, t.soulLimit() ? 1 : 0, 1, true, false),
                    new TreeNode("soul_future_1", "soul_limit", -55, 22, "", "", null, null, 0, 1, false, true),
                    new TreeNode("soul_future_2", "soul_limit", 55, 22, "", "", null, null, 0, 1, false, true)
            );
            case MIND -> List.of(
                    new TreeNode("mind_limit", null, 0, -45, "perk.baseverse.mind.limit", "perk.baseverse.limit.desc", null, null, t.mindLimit() ? 1 : 0, 1, true, false),
                    new TreeNode("mind_future_1", "mind_limit", -55, 22, "", "", null, null, 0, 1, false, true),
                    new TreeNode("mind_future_2", "mind_limit", 55, 22, "", "", null, null, 0, 1, false, true)
            );
            case NONVERBAL -> List.of();
        };
    }

    private List<TreeNode> buildMagicNodes(SkillTreeData t) {
        List<TreeNode> list = new ArrayList<>();
        list.add(new TreeNode("magic_limit", null, 0, -108, "perk.baseverse.magic.limit", "perk.baseverse.limit.desc", null, null, t.magicLimit() ? 1 : 0, 1, true, false));
        list.add(new TreeNode("magic_mindful", "magic_limit", 0, -64, "perk.baseverse.magic.mindful", "perk.baseverse.magic.mindful.desc", null, null, t.magicMindful() ? 1 : 0, 1, t.magicLimit(), false));

        int colStep = 216;
        String[] tiers = {"low", "scholar", "core", "extreme"};
        String[] resIds = {"res1", "res2", "res3"};
        String[] tierKeys = {"tier.baseverse.low", "tier.baseverse.scholar", "tier.baseverse.core", "tier.baseverse.extreme"};
        String[] tierNameKeys = {"perk.baseverse.school.low", "perk.baseverse.school.scholar", "perk.baseverse.school.core", "perk.baseverse.school.extreme"};
        String[] discs = {"verbal", "nonverbal", "circles", "rituals", "invention"};
        String[] discNameKeys = {
                "perk.baseverse.form.verbal",
                "perk.baseverse.form.nonverbal",
                "perk.baseverse.form.circles",
                "perk.baseverse.form.rituals",
                "perk.baseverse.form.invention"
        };
        int[] discOffsetsX = {-84, -52, -20, 20, 52};

        List<String> schools = LifeStatsData.MAGIC_SCHOOLS;
        for (int i = 0; i < schools.size(); i++) {
            String s = schools.get(i);
            String sKey = "school.baseverse." + s;
            int bx = (i - 4) * colStep;

            String prevId = "magic_mindful";
            boolean prevUnlocked = t.magicMindful();

            for (int tierIdx = 0; tierIdx < tiers.length; tierIdx++) {
                String tier = tiers[tierIdx];
                String tierId = "ms_" + s + "_" + tier;
                int ty = 4 + tierIdx * 136;
                boolean hasTier = t.magicNodeRank(tierId) > 0;

                list.add(new TreeNode(tierId, prevId, bx, ty, tierNameKeys[tierIdx], "perk.baseverse.school.tier.desc", sKey, null, t.magicNodeRank(tierId), 1, prevUnlocked, false));

                // All 5 disciplines branch from each tier
                for (int d = 0; d < discs.length; d++) {
                    String discId = tierId + "_" + discs[d];
                    list.add(new TreeNode(
                            discId,
                            tierId,
                            bx + discOffsetsX[d],
                            ty + 34,
                            discNameKeys[d],
                            "perk.baseverse.form.desc",
                            sKey,
                            tierKeys[tierIdx],
                            t.magicNodeRank(discId),
                            1,
                            hasTier,
                            false
                    ));
                }

                // Circle speed perk branching down from Magic Circles
                String circlesId = tierId + "_circles";
                String cspeedId = tierId + "_cspeed";
                list.add(new TreeNode(
                        cspeedId,
                        circlesId,
                        bx - 32,
                        ty + 68,
                        "perk.baseverse.form.cspeed",
                        "perk.baseverse.form.cspeed.desc",
                        sKey,
                        tierKeys[tierIdx],
                        t.magicNodeRank(cspeedId),
                        1,
                        t.magicNodeRank(circlesId) > 0,
                        false
                ));

                if (tierIdx < resIds.length) {
                    String resId = "ms_" + s + "_" + resIds[tierIdx];
                    boolean hasRes = t.magicNodeRank(resId) > 0;
                    list.add(new TreeNode(resId, tierId, bx, ty + 86, "perk.baseverse.magic.endurance", "perk.baseverse.magic.endurance.desc", null, null, t.magicNodeRank(resId), 1, hasTier, false));
                    prevId = resId;
                    prevUnlocked = hasRes;
                }
            }
        }
        return list;
    }

    private TreeNode findNode(List<TreeNode> nodes, String id) {
        for (TreeNode n : nodes) {
            if (n.id().equals(id)) {
                return n;
            }
        }
        return null;
    }

    private void renderNonVerbalBinder(GuiGraphics g, LifeStatsData data, int mouseX, int mouseY) {
        int vx = left + 10;
        int vy = top + 62;
        int vw = GUI_W - 20;
        int vh = GUI_H - 72;

        boolean unlocked = data.tree().magicNodeRank("ms_high_low_nonverbal") > 0;
        Component headerMsg = unlocked
                ? Component.translatable("screen.baseverse.numpad.hint")
                : Component.translatable("screen.baseverse.numpad.locked");
        g.drawString(this.font, headerMsg, left + 12, top + 48, unlocked ? 0xFFE9D5FF : 0xFFF87171, true);

        g.fillGradient(vx, vy, vx + vw, vy + vh, 0xFF050711, 0xFF0C081B);
        g.renderOutline(vx - 1, vy - 1, vw + 2, vh + 2, 0xFF2E2652);

        // Left: 5 Non-Verbal High Magic spells
        List<String> spells = NonVerbalMagicManager.HIGH_NONVERBAL_SPELLS;
        for (int i = 0; i < spells.size(); i++) {
            String sp = spells.get(i);
            int sx = vx + 8;
            int sy = vy + 10 + i * 30;
            int sw = 152;
            int sh = 24;
            boolean sel = sp.equals(selectedSpellId);
            boolean hov = mouseX >= sx && mouseX <= sx + sw && mouseY >= sy && mouseY <= sy + sh;

            g.fill(sx, sy, sx + sw, sy + sh, sel ? 0xAA4C1D95 : (hov ? 0x552E1065 : 0xAA111424));
            g.renderOutline(sx, sy, sw, sh, sel ? 0xFFFBBF24 : 0xFF333B5C);
            g.drawString(this.font, Component.translatable("spell.baseverse." + sp), sx + 6, sy + 8, sel ? 0xFFFDE047 : 0xFFE2E8F0, true);

            if (hov) {
                g.renderComponentTooltip(this.font, List.of(
                        Component.translatable("spell.baseverse." + sp),
                        Component.translatable("spell.baseverse." + sp + ".desc")
                ), mouseX, mouseY);
            }
        }

        // Right: 3x3 Numpad grid (7 8 9 / 4 5 6 / 1 2 3)
        int[][] grid = {{7, 8, 9}, {4, 5, 6}, {1, 2, 3}};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slot = grid[row][col];
                int bx = vx + 174 + col * 54;
                int by = vy + 12 + row * 50;
                int bw = 48;
                int bh = 44;
                boolean hov = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;
                String bound = data.tree().getNumpadSpell(slot);

                g.fill(bx, by, bx + bw, by + bh, bound.isEmpty() ? (hov ? 0xFF1A2036 : 0xFF0E1220) : 0xFF1F1638);
                g.renderOutline(bx, by, bw, bh, bound.isEmpty() ? 0xFF333B5C : 0xFFA855F7);
                g.drawString(this.font, "Num " + slot, bx + 5, by + 4, 0xFF94A3B8, false);
                if (!bound.isEmpty()) {
                    Component shortName = Component.translatable("spell.baseverse." + bound + ".short");
                    g.drawString(this.font, shortName, bx + 5, by + 20, 0xFFE9D5FF, true);
                } else {
                    g.drawString(this.font, "-", bx + 21, by + 20, 0xFF475569, false);
                }
            }
        }
    }

    private boolean handleNonVerbalClick(LifeStatsData data, int vx, int vy, double mouseX, double mouseY) {
        List<String> spells = NonVerbalMagicManager.HIGH_NONVERBAL_SPELLS;
        for (int i = 0; i < spells.size(); i++) {
            int sx = vx + 8;
            int sy = vy + 10 + i * 30;
            if (mouseX >= sx && mouseX <= sx + 152 && mouseY >= sy && mouseY <= sy + 24) {
                this.selectedSpellId = spells.get(i);
                return true;
            }
        }

        if (data.tree().magicNodeRank("ms_high_low_nonverbal") <= 0) {
            return true;
        }

        int[][] grid = {{7, 8, 9}, {4, 5, 6}, {1, 2, 3}};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slot = grid[row][col];
                int bx = vx + 174 + col * 54;
                int by = vy + 12 + row * 50;
                if (mouseX >= bx && mouseX <= bx + 48 && mouseY >= by && mouseY <= by + 44) {
                    String current = data.tree().getNumpadSpell(slot);
                    String next = current.equals(selectedSpellId) ? "" : selectedSpellId;
                    PacketDistributor.sendToServer(new BindNumpadSpellPayload(slot, next));
                    if (this.minecraft != null) {
                        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    }
                    return true;
                }
            }
        }
        return true;
    }

    private AspectStat getActiveStat(LifeStatsData data) {
        return switch (activeTab) {
            case BODY -> data.body();
            case MAGIC, NONVERBAL -> data.magic();
            case SOUL -> data.soul();
            case MIND -> data.mind();
        };
    }

    private float getActiveMaxLimit(LifeStatsData data) {
        return switch (activeTab) {
            case BODY -> data.bodyMaxExhaustion();
            case MAGIC, NONVERBAL -> data.magicMaxExhaustion();
            case SOUL -> data.soulMaxExhaustion();
            case MIND -> data.mindMaxExhaustion();
        };
    }

    private int getActiveAccent() {
        return switch (activeTab) {
            case BODY -> 0xFFEF4444;
            case MAGIC, NONVERBAL -> 0xFFA855F7;
            case SOUL -> 0xFF38BDF8;
            case MIND -> 0xFFF59E0B;
        };
    }

    private int getActiveGlow() {
        return switch (activeTab) {
            case BODY -> 0xFFFCA5A5;
            case MAGIC, NONVERBAL -> 0xFFE9D5FF;
            case SOUL -> 0xFFBAE6FD;
            case MIND -> 0xFFFDE68A;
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
            String argKey,
            String arg2Key,
            int rank,
            int maxRank,
            boolean parentUnlocked,
            boolean placeholder
    ) {
    }
}
