package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.block.foundation.FoundationDestructionBlockEntity;
import com.arcanihil.baseverse.block.foundation.FoundationDestructionBlockEntity.CoreRole;
import com.arcanihil.baseverse.block.foundation.ModBlockEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Custom 3D renderer for the Destruction Foundation and the 7-block Destruction Core multiblock.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class FoundationDestructionRenderer implements BlockEntityRenderer<FoundationDestructionBlockEntity> {
    public FoundationDestructionRenderer(BlockEntityRendererProvider.Context context) {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FOUNDATION_DESTRUCTION.get(), FoundationDestructionRenderer::new);
    }

    @Override
    public void render(FoundationDestructionBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (be.getLevel() == null || be.getCoreRole() == CoreRole.SATELLITE) {
            return;
        }

        boolean isCore = be.getCoreRole() == CoreRole.CENTER;
        float time = (be.getLevel().getGameTime() % 24000L) + partialTick;
        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());

        // 1. Orbiting scarlet energy rings (expanded around the 7-block Core when formed)
        renderOrbitingRings(poseStack, vc, time, isCore);

        // 2. Jagged 3D scarlet lightning bolt to current target
        BlockPos target = be.getCurrentTarget();
        if (target == null) {
            return;
        }

        float elapsed = (float) (be.getLevel().getGameTime() - be.getTargetStartTime()) + partialTick;
        float progress = Mth.clamp(elapsed / FoundationDestructionBlockEntity.TRAVEL_TICKS, 0.08F, 1.0F);

        BlockPos origin = be.getBlockPos();
        Vec3 start = new Vec3(0.5, 0.5, 0.5);
        Vec3 end = new Vec3(
                target.getX() - origin.getX() + 0.5,
                target.getY() - origin.getY() + 0.5,
                target.getZ() - origin.getZ() + 0.5
        );

        long flickerTick = be.getLevel().getGameTime() / 2L;
        Random rng = new Random(be.getBoltSeed() ^ (flickerTick * 0x9E3779B97F4A7C15L));

        int segments = Mth.clamp((int) Math.ceil(start.distanceTo(end) * 1.4), 6, 18);
        List<Vec3> mainBolt = buildLightningPoints(start, end, segments, isCore ? 0.65 : 0.45, rng);

        int activeCount = Math.max(2, (int) Math.ceil(progress * mainBolt.size()));
        float scale = isCore ? 2.1F : 1.0F;
        float pulse = (0.85F + 0.30F * Mth.sin(time * 0.9F)) * scale;
        Matrix4f mat = poseStack.last().pose();

        for (int i = 0; i < activeCount - 1 && i + 1 < mainBolt.size(); i++) {
            Vec3 a = mainBolt.get(i);
            Vec3 b = mainBolt.get(i + 1);
            drawQuadBeam(mat, vc, a, b, 0.085F * pulse, 255, 20, 46, 175);
            drawQuadBeam(mat, vc, a, b, 0.032F * pulse, 255, 215, 225, 245);
        }

        // 3. Branching secondary lightning forks
        int forkCount = isCore ? 3 : 2;
        if (progress > 0.35F && mainBolt.size() >= 4) {
            for (int f = 0; f < forkCount; f++) {
                int branchIdx = 1 + rng.nextInt(Math.max(1, activeCount - 2));
                Vec3 branchStart = mainBolt.get(branchIdx);
                double spread = isCore ? 3.2 : 2.2;
                Vec3 branchEnd = branchStart.add(
                        (rng.nextDouble() - 0.5) * spread,
                        (rng.nextDouble() - 0.5) * spread * 0.8,
                        (rng.nextDouble() - 0.5) * spread
                );
                List<Vec3> fork = buildLightningPoints(branchStart, branchEnd, 4, 0.25, rng);
                for (int i = 0; i < fork.size() - 1; i++) {
                    drawQuadBeam(mat, vc, fork.get(i), fork.get(i + 1), 0.045F * scale, 255, 35, 65, 145);
                    drawQuadBeam(mat, vc, fork.get(i), fork.get(i + 1), 0.016F * scale, 255, 220, 230, 220);
                }
            }
        }

        // 4. Glowing scarlet fracture cage around target area (1x1x1 or 3x3x3 for Core)
        if (progress > 0.65F) {
            float cageAlpha = (progress - 0.65F) / 0.35F;
            int a = (int) (190 * cageAlpha);
            drawTargetCage(mat, vc, end, isCore ? 1.53F : 0.53F, isCore ? 0.045F : 0.024F, a);
        }
    }

    private static void renderOrbitingRings(PoseStack poseStack, VertexConsumer vc, float time, boolean isCore) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);

        float r1 = isCore ? 2.05F : 0.78F;
        float r2 = isCore ? 1.80F : 0.66F;
        float w1 = isCore ? 0.055F : 0.028F;
        float w2 = isCore ? 0.042F : 0.022F;
        int sides = isCore ? 20 : 12;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 4.5F));
        poseStack.mulPose(Axis.XP.rotationDegrees(32.0F));
        drawRing(poseStack.last().pose(), vc, r1, w1, sides, 255, 28, 52, 185);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-time * 6.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(55.0F));
        drawRing(poseStack.last().pose(), vc, r2, w2, sides, 255, 175, 190, 210);
        poseStack.popPose();

        if (isCore) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(time * 5.2F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(25.0F));
            drawRing(poseStack.last().pose(), vc, 1.62F, 0.036F, sides, 255, 45, 70, 170);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void drawRing(Matrix4f mat, VertexConsumer vc, float radius, float width, int sides,
                                 int r, int g, int b, int a) {
        for (int i = 0; i < sides; i++) {
            float a1 = (float) (i * Math.PI * 2.0 / sides);
            float a2 = (float) ((i + 1) * Math.PI * 2.0 / sides);
            Vec3 p1 = new Vec3(Math.cos(a1) * radius, 0, Math.sin(a1) * radius);
            Vec3 p2 = new Vec3(Math.cos(a2) * radius, 0, Math.sin(a2) * radius);
            drawQuadBeam(mat, vc, p1, p2, width, r, g, b, a);
        }
    }

    private static void drawTargetCage(Matrix4f mat, VertexConsumer vc, Vec3 center, float half, float width, int alpha) {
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
            drawQuadBeam(mat, vc, c[e[0]], c[e[1]], width, 255, 40, 65, alpha);
        }
    }

    private static List<Vec3> buildLightningPoints(Vec3 start, Vec3 end, int segments, double jitterScale, Random rng) {
        List<Vec3> pts = new ArrayList<>(segments + 1);
        pts.add(start);
        double len = start.distanceTo(end);
        double scale = Math.min(1.6, Math.max(0.35, len * 0.14)) * jitterScale;
        for (int i = 1; i < segments; i++) {
            double t = (double) i / segments;
            double env = Math.sin(t * Math.PI);
            Vec3 base = start.lerp(end, t);
            pts.add(base.add(
                    (rng.nextDouble() - 0.5) * 2.0 * scale * env,
                    (rng.nextDouble() - 0.5) * 1.6 * scale * env,
                    (rng.nextDouble() - 0.5) * 2.0 * scale * env
            ));
        }
        pts.add(end);
        return pts;
    }

    private static void drawQuadBeam(Matrix4f mat, VertexConsumer vc, Vec3 a, Vec3 b, float halfWidth,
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

    @Override
    public boolean shouldRenderOffScreen(FoundationDestructionBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public AABB getRenderBoundingBox(FoundationDestructionBlockEntity be) {
        return AABB.INFINITE;
    }
}
