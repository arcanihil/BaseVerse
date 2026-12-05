package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.CurseClientHandler.ClientCurseState;
import com.arcanihil.baseverse.foundation.Foundation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.joml.Matrix4f;

/**
 * Renders a symmetric shattering-glass HUD overlay: cracks spread across the screen,
 * then the screen shatters into flying/falling glass shards over a pitch-black void.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class SymmetryHudOverlay {
    private static final int RAYS = 16;
    private static final int RINGS = 3;

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        ClientCurseState state = CurseClientHandler.get(mc.player.getId());
        if (state == null || state.foundation != Foundation.SYMMETRY) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        float cx = w * 0.5F;
        float cy = h * 0.5F;
        float maxR = (float) Math.hypot(cx, cy) * 1.15F;

        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float progress = Mth.clamp((state.tick + partial) / Math.max(1.0F, state.duration), 0.0F, 1.0F);
        float crackReach = Mth.clamp(progress / 0.52F, 0.04F, 1.0F);
        float shatterT = Mth.clamp((progress - 0.52F) / 0.48F, 0.0F, 1.0F);

        Matrix4f mat = graphics.pose().last().pose();
        VertexConsumer vc = graphics.bufferSource().getBuffer(RenderType.gui());

        // Precompute static symmetric crack vertices
        float[][] vx = new float[RINGS][RAYS];
        float[][] vy = new float[RINGS][RAYS];
        for (int i = 0; i < RAYS; i++) {
            double baseAngle = i * Math.PI * 2.0 / RAYS;
            for (int seg = 1; seg <= RINGS; seg++) {
                double kink = ((i + seg) % 2 == 0 ? 1 : -1) * 0.08;
                double ang = baseAngle + kink;
                float r = maxR * (seg / (float) RINGS);
                vx[seg - 1][i] = cx + (float) (Math.cos(ang) * r);
                vy[seg - 1][i] = cy + (float) (Math.sin(ang) * r);
            }
        }

        if (shatterT <= 0.0F) {
            // Phase 1: Stress vignette + spreading symmetric cracks
            fillScreenQuad(mat, vc, w, h, 210, 180, 255, (int) (35 * crackReach));
            drawCracks(mat, vc, cx, cy, vx, vy, crackReach);
        } else {
            // Phase 2: Pitch-black void behind flying, tumbling glass shards
            int voidAlpha = (int) Mth.clamp(shatterT * 520.0F, 0.0F, 255.0F);
            fillScreenQuad(mat, vc, w, h, 0, 0, 0, voidAlpha);

            float shardFade = 1.0F - Mth.clamp((shatterT - 0.72F) / 0.28F, 0.0F, 1.0F);

            // Inner ring of triangular shards around center
            for (int i = 0; i < RAYS; i++) {
                int next = (i + 1) % RAYS;
                drawFlyingShard(
                        mat, vc, cx, cy,
                        cx, cy, vx[0][i], vy[0][i], vx[0][next], vy[0][next],
                        shatterT, i, 0, shardFade
                );
            }

            // Outer rings of quadrilateral glass shards
            for (int ring = 1; ring < RINGS; ring++) {
                for (int i = 0; i < RAYS; i++) {
                    int next = (i + 1) % RAYS;
                    drawFlyingShard(
                            mat, vc, cx, cy,
                            vx[ring - 1][i], vy[ring - 1][i],
                            vx[ring][i], vy[ring][i],
                            vx[ring][next], vy[ring][next],
                            vx[ring - 1][next], vy[ring - 1][next],
                            shatterT, i, ring, shardFade
                    );
                }
            }
        }

        graphics.flush();
    }

    private static void drawCracks(Matrix4f mat, VertexConsumer vc, float cx, float cy,
                                   float[][] vx, float[][] vy, float crackReach) {
        for (int i = 0; i < RAYS; i++) {
            float prevX = cx;
            float prevY = cy;
            for (int seg = 0; seg < RINGS; seg++) {
                float startT = seg / (float) RINGS;
                if (crackReach <= startT) {
                    break;
                }
                float localT = Mth.clamp((crackReach - startT) * RINGS, 0.0F, 1.0F);
                float nx = Mth.lerp(localT, prevX, vx[seg][i]);
                float ny = Mth.lerp(localT, prevY, vy[seg][i]);

                drawLineQuad(mat, vc, prevX, prevY, nx, ny, 1.8F, 255, 255, 255, 240);
                drawLineQuad(mat, vc, prevX, prevY, nx, ny, 3.6F, 200, 158, 255, 115);

                prevX = vx[seg][i];
                prevY = vy[seg][i];
            }
        }

        for (int ring = 0; ring < RINGS; ring++) {
            float ringAppear = Mth.clamp((crackReach - (ring * 0.25F)) * 3.5F, 0.0F, 1.0F);
            if (ringAppear <= 0.0F) {
                continue;
            }
            int alpha = (int) (215 * ringAppear);
            for (int i = 0; i < RAYS; i++) {
                int next = (i + 1) % RAYS;
                drawLineQuad(mat, vc, vx[ring][i], vy[ring][i], vx[ring][next], vy[ring][next],
                        1.4F, 255, 255, 255, alpha);
            }
        }
    }

    private static void drawFlyingShard(Matrix4f mat, VertexConsumer vc, float cx, float cy,
                                        float x1, float y1, float x2, float y2, float x3, float y3,
                                        float t, int idx, int ring, float fade) {
        drawFlyingShard(mat, vc, cx, cy, x1, y1, x2, y2, x3, y3, x1, y1, t, idx, ring, fade);
    }

    private static void drawFlyingShard(Matrix4f mat, VertexConsumer vc, float cx, float cy,
                                        float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4,
                                        float t, int idx, int ring, float fade) {
        float midX = (x1 + x2 + x3 + x4) * 0.25F;
        float midY = (y1 + y2 + y3 + y4) * 0.25F;
        float dirX = midX - cx;
        float dirY = midY - cy;
        float dist = Math.max(1.0F, Mth.sqrt(dirX * dirX + dirY * dirY));

        // Deterministic velocity, gravity, and spin per shard
        float speed = 95.0F + ((idx * 37 + ring * 53) % 85);
        float offsetX = (dirX / dist) * speed * t;
        float offsetY = (dirY / dist) * speed * t + (210.0F * t * t);
        float rot = ((idx % 2 == 0 ? 1 : -1) * (1.2F + ring * 0.5F)) * t;
        float scale = 1.0F - 0.25F * t;

        float[] sx = {x1, x2, x3, x4};
        float[] sy = {y1, y2, y3, y4};
        float cos = Mth.cos(rot);
        float sin = Mth.sin(rot);

        for (int k = 0; k < 4; k++) {
            float rx = (sx[k] - midX) * scale;
            float ry = (sy[k] - midY) * scale;
            sx[k] = midX + offsetX + (rx * cos - ry * sin);
            sy[k] = midY + offsetY + (rx * sin + ry * cos);
        }

        int fillAlpha = (int) (135 * fade);
        int edgeAlpha = (int) (240 * fade);

        // Translucent reflective glass shard fill
        vc.addVertex(mat, sx[0], sy[0], 0).setColor(225, 205, 255, fillAlpha);
        vc.addVertex(mat, sx[1], sy[1], 0).setColor(185, 145, 245, fillAlpha);
        vc.addVertex(mat, sx[2], sy[2], 0).setColor(245, 235, 255, fillAlpha);
        vc.addVertex(mat, sx[3], sy[3], 0).setColor(205, 175, 255, fillAlpha);

        // Crisp white shard edges
        drawLineQuad(mat, vc, sx[0], sy[0], sx[1], sy[1], 1.4F, 255, 255, 255, edgeAlpha);
        drawLineQuad(mat, vc, sx[1], sy[1], sx[2], sy[2], 1.4F, 255, 255, 255, edgeAlpha);
        drawLineQuad(mat, vc, sx[2], sy[2], sx[3], sy[3], 1.4F, 255, 255, 255, edgeAlpha);
        drawLineQuad(mat, vc, sx[3], sy[3], sx[0], sy[0], 1.4F, 255, 255, 255, edgeAlpha);
    }

    private static void fillScreenQuad(Matrix4f mat, VertexConsumer vc, int w, int h, int r, int g, int b, int a) {
        vc.addVertex(mat, 0, 0, 0).setColor(r, g, b, a);
        vc.addVertex(mat, 0, h, 0).setColor(r, g, b, a);
        vc.addVertex(mat, w, h, 0).setColor(r, g, b, a);
        vc.addVertex(mat, w, 0, 0).setColor(r, g, b, a);
    }

    private static void drawLineQuad(Matrix4f mat, VertexConsumer vc, float x1, float y1, float x2, float y2,
                                     float thickness, int r, int g, int b, int a) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 0.001F) {
            return;
        }
        float nx = (-dy / len) * (thickness * 0.5F);
        float ny = (dx / len) * (thickness * 0.5F);

        vc.addVertex(mat, x1 - nx, y1 - ny, 0).setColor(r, g, b, a);
        vc.addVertex(mat, x1 + nx, y1 + ny, 0).setColor(r, g, b, a);
        vc.addVertex(mat, x2 + nx, y2 + ny, 0).setColor(r, g, b, a);
        vc.addVertex(mat, x2 - nx, y2 - ny, 0).setColor(r, g, b, a);
    }
}
