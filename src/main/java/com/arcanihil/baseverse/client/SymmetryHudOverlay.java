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
 * Renders a symmetric shattering-glass HUD overlay across the entire screen
 * when the player is cursed by Foundation: Symmetry.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class SymmetryHudOverlay {
    private static final int RAYS = 16;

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
        float maxR = (float) Math.hypot(cx, cy) * 1.08F;

        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float progress = Mth.clamp((state.tick + partial) / Math.max(1.0F, state.duration), 0.0F, 1.0F);
        float shatterT = Mth.clamp((progress - 0.68F) / 0.32F, 0.0F, 1.0F);

        Matrix4f mat = graphics.pose().last().pose();
        VertexConsumer vc = graphics.bufferSource().getBuffer(RenderType.gui());

        // Subtle lilac-white vignette as the glass stresses
        int bgAlpha = (int) (35 + progress * 65);
        fillScreenQuad(mat, vc, w, h, 200, 165, 255, bgAlpha);

        // Symmetric radial crack rays + concentric spiderweb rings
        float crackReach = Mth.clamp(progress / 0.68F, 0.05F, 1.0F);
        float[][] ringX = new float[3][RAYS];
        float[][] ringY = new float[3][RAYS];

        for (int i = 0; i < RAYS; i++) {
            double baseAngle = i * Math.PI * 2.0 / RAYS;
            float prevX = cx;
            float prevY = cy;

            for (int seg = 1; seg <= 3; seg++) {
                float segFrac = seg / 3.0F;
                if (crackReach < (seg - 1) / 3.0F) {
                    break;
                }
                float localFrac = Mth.clamp((crackReach - (seg - 1) / 3.0F) * 3.0F, 0.0F, 1.0F);
                double kink = ((i + seg) % 2 == 0 ? 1 : -1) * 0.07;
                double ang = baseAngle + kink;
                float r = maxR * segFrac * localFrac;

                // Drift shards outward when shattering
                float drift = shatterT * shatterT * (18.0F + seg * 14.0F);
                float nx = cx + (float) (Math.cos(ang) * (r + drift));
                float ny = cy + (float) (Math.sin(ang) * (r + drift)) + shatterT * shatterT * 22.0F;

                ringX[seg - 1][i] = nx;
                ringY[seg - 1][i] = ny;

                drawLineQuad(mat, vc, prevX, prevY, nx, ny, 1.6F, 255, 255, 255, 235);
                drawLineQuad(mat, vc, prevX, prevY, nx, ny, 3.2F, 200, 158, 255, 110);
                prevX = nx;
                prevY = ny;
            }
        }

        // Concentric fracture rings + separated glass shard panes
        for (int ring = 0; ring < 3; ring++) {
            float ringAppear = Mth.clamp((crackReach - (ring * 0.28F)) * 3.5F, 0.0F, 1.0F);
            if (ringAppear <= 0.0F) {
                continue;
            }
            for (int i = 0; i < RAYS; i++) {
                int next = (i + 1) % RAYS;
                float x1 = ringX[ring][i];
                float y1 = ringY[ring][i];
                float x2 = ringX[ring][next];
                float y2 = ringY[ring][next];
                if (x1 == 0 && y1 == 0) {
                    continue;
                }
                if (x2 == 0 && y2 == 0) {
                    continue;
                }

                // Draw shifting translucent glass shard polygons during shatter
                if (shatterT > 0.01F && ring > 0) {
                    float ix1 = ringX[ring - 1][i];
                    float iy1 = ringY[ring - 1][i];
                    float ix2 = ringX[ring - 1][next];
                    float iy2 = ringY[ring - 1][next];
                    float sep = shatterT * ((i % 2 == 0) ? 10.0F : -6.0F);
                    int shardAlpha = (int) (95 * shatterT);
                    vc.addVertex(mat, ix1 + sep, iy1 + sep, 0).setColor(235, 215, 255, shardAlpha);
                    vc.addVertex(mat, x1 + sep, y1 + sep, 0).setColor(200, 165, 255, shardAlpha);
                    vc.addVertex(mat, x2 + sep, y2 + sep, 0).setColor(255, 255, 255, shardAlpha);
                    vc.addVertex(mat, ix2 + sep, iy2 + sep, 0).setColor(220, 190, 255, shardAlpha);
                }

                int alpha = (int) (210 * ringAppear);
                drawLineQuad(mat, vc, x1, y1, x2, y2, 1.3F, 255, 255, 255, alpha);
            }
        }

        // Final bright flash as the screen shatters completely
        if (shatterT > 0.75F) {
            int flash = (int) (((shatterT - 0.75F) / 0.25F) * 180);
            fillScreenQuad(mat, vc, w, h, 245, 230, 255, flash);
        }

        graphics.flush();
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
