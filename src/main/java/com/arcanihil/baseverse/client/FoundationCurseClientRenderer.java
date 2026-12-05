package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.client.CurseClientHandler.ClientCurseState;
import com.arcanihil.baseverse.foundation.Foundation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Renders cinematic 3D Foundation death animations around/across the cursed player.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class FoundationCurseClientRenderer {
    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        Player player = event.getEntity();
        ClientCurseState state = CurseClientHandler.get(player.getId());
        if (state == null) {
            return;
        }
        float progress = Mth.clamp((state.tick + event.getPartialTick()) / Math.max(1.0F, state.duration), 0.0F, 1.0F);
        float time = (player.level().getGameTime() % 24000L) + event.getPartialTick();

        switch (state.foundation) {
            case DESTRUCTION -> renderDestructionCracks(event.getPoseStack(), event.getMultiBufferSource(), progress, time, player.getId());
            case IDEAL -> renderIdealTransformation(event.getPoseStack(), event.getMultiBufferSource(), progress, event.getPackedLight());
            default -> {
            }
        }
    }

    private static void renderDestructionCracks(PoseStack poseStack, MultiBufferSource buffer,
                                                float progress, float time, int entityId) {
        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        poseStack.pushPose();

        // Subtle accelerating vibration as the body is about to shatter
        float shake = progress * progress * 0.035F;
        poseStack.translate(
                Mth.sin(time * 2.7F) * shake,
                0.0,
                Mth.cos(time * 3.1F) * shake
        );

        Matrix4f mat = poseStack.last().pose();
        long flicker = (long) (time / 2.0F);
        Random rng = new Random(entityId * 31L + flicker * 0x9E3779B97F4A7C15L);

        // 1. Scarlet lightning cracks crawling up the player's body (feet -> torso -> head)
        int crackCount = 4 + (int) (progress * 8);
        float maxHeight = 0.25F + progress * 1.65F;
        float width = 0.022F + progress * 0.032F;

        for (int c = 0; c < crackCount; c++) {
            double baseAngle = (c * Math.PI * 2.0 / crackCount) + rng.nextDouble() * 0.5;
            double radius = 0.28 + rng.nextDouble() * 0.14;
            Vec3 prev = new Vec3(Math.cos(baseAngle) * radius, 0.05, Math.sin(baseAngle) * radius);

            int segments = 5;
            for (int s = 1; s <= segments; s++) {
                float segT = (float) s / segments;
                double y = segT * maxHeight;
                double angle = baseAngle + (rng.nextDouble() - 0.5) * 0.9;
                double r = 0.24 + rng.nextDouble() * 0.18 + (progress * 0.08 * segT);
                Vec3 next = new Vec3(Math.cos(angle) * r, y, Math.sin(angle) * r);

                drawBeam(mat, vc, prev, next, width, 255, 22, 46, 195);
                drawBeam(mat, vc, prev, next, width * 0.38F, 255, 220, 230, 245);
                prev = next;
            }
        }

        // 2. Tightening scarlet rings around the player
        poseStack.pushPose();
        poseStack.translate(0.0, 0.95, 0.0);
        float ringRadius = Mth.lerp(progress, 1.15F, 0.42F);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (4.0F + progress * 10.0F)));
        poseStack.mulPose(Axis.XP.rotationDegrees(28.0F));
        drawRing(poseStack.last().pose(), vc, ringRadius, 0.028F, 16, 255, 28, 52, 190);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-time * (5.0F + progress * 12.0F)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(52.0F));
        drawRing(poseStack.last().pose(), vc, ringRadius * 0.85F, 0.022F, 16, 255, 185, 200, 215);
        poseStack.popPose();

        poseStack.popPose();
        poseStack.popPose();
    }

    private static void renderIdealTransformation(PoseStack poseStack, MultiBufferSource buffer,
                                                  float progress, int packedLight) {
        // 1. Growing Foundation: Ideal block enveloping the player
        float eased = progress * progress * (3.0F - 2.0F * progress);
        float blockScale = Mth.lerp(eased, 0.20F, 1.15F);
        float spin = (1.0F - eased) * (1.0F - eased) * 240.0F;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.85, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.scale(blockScale, blockScale * 1.45F * (1.0F - eased * 0.25F), blockScale);
        poseStack.translate(-0.5, -0.5, -0.5);

        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                ModBlocks.FOUNDATION_IDEAL.get().defaultBlockState(),
                poseStack,
                buffer,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY,
                null
        );
        poseStack.popPose();

        // 2. Contracting emerald geometric frame locking around the player
        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(0.0, 0.85, 0.0);
        float half = Mth.lerp(eased, 1.40F, 0.60F);
        Matrix4f mat = poseStack.last().pose();
        drawCubeWireframe(mat, vc, Vec3.ZERO, half, 0.025F, 46, 224, 128, (int) (140 + 110 * eased));
        poseStack.popPose();
    }

    private static void drawCubeWireframe(Matrix4f mat, VertexConsumer vc, Vec3 center, float half, float width,
                                          int r, int g, int b, int alpha) {
        Vec3[] c = new Vec3[]{
                center.add(-half, -half, -half), center.add(half, -half, -half),
                center.add(half, -half, half), center.add(-half, -half, half),
                center.add(-half, half, -half), center.add(half, half, -half),
                center.add(half, half, half), center.add(-half, half, half)
        };
        int[][] edges = {
                {0, 1}, {1, 2}, {2, 3}, {3, 0},
                {4, 5}, {5, 6}, {6, 7}, {7, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] e : edges) {
            drawBeam(mat, vc, c[e[0]], c[e[1]], width, r, g, b, alpha);
        }
    }

    private static void drawRing(Matrix4f mat, VertexConsumer vc, float radius, float width, int sides,
                                 int r, int g, int b, int a) {
        for (int i = 0; i < sides; i++) {
            float a1 = (float) (i * Math.PI * 2.0 / sides);
            float a2 = (float) ((i + 1) * Math.PI * 2.0 / sides);
            Vec3 p1 = new Vec3(Math.cos(a1) * radius, 0, Math.sin(a1) * radius);
            Vec3 p2 = new Vec3(Math.cos(a2) * radius, 0, Math.sin(a2) * radius);
            drawBeam(mat, vc, p1, p2, width, r, g, b, a);
        }
    }

    private static void drawBeam(Matrix4f mat, VertexConsumer vc, Vec3 a, Vec3 b, float halfWidth,
                                 int r, int g, int bl, int alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 up = Math.abs(dir.y) > 0.9 * dir.length() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side1 = dir.cross(up).normalize().scale(halfWidth);
        Vec3 side2 = dir.cross(side1).normalize().scale(halfWidth);

        emitDoubleQuad(mat, vc, a, b, side1, r, g, bl, alpha);
        emitDoubleQuad(mat, vc, a, b, side2, r, g, bl, alpha);
    }

    private static void emitDoubleQuad(Matrix4f mat, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 offset,
                                       int r, int g, int bl, int alpha) {
        Vec3 a1 = a.subtract(offset);
        Vec3 a2 = a.add(offset);
        Vec3 b1 = b.subtract(offset);
        Vec3 b2 = b.add(offset);

        vc.addVertex(mat, (float) a1.x, (float) a1.y, (float) a1.z).setColor(r, g, bl, alpha);
        vc.addVertex(mat, (float) a2.x, (float) a2.y, (float) a2.z).setColor(r, g, bl, alpha);
        vc.addVertex(mat, (float) b2.x, (float) b2.y, (float) b2.z).setColor(r, g, bl, alpha);
        vc.addVertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).setColor(r, g, bl, alpha);

        vc.addVertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).setColor(r, g, bl, alpha);
        vc.addVertex(mat, (float) b2.x, (float) b2.y, (float) b2.z).setColor(r, g, bl, alpha);
        vc.addVertex(mat, (float) a2.x, (float) a2.y, (float) a2.z).setColor(r, g, bl, alpha);
        vc.addVertex(mat, (float) a1.x, (float) a1.y, (float) a1.z).setColor(r, g, bl, alpha);
    }
}
