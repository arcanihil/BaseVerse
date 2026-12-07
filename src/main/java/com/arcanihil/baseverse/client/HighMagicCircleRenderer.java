package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.block.foundation.ModBlockEntities;
import com.arcanihil.baseverse.magic.high.HighMagicCircleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/**
 * Renders the permanent glowing white concentric rings (2 * tier) and sacred geometry
 * of the High Magic Circle, plus the floating conjured item in the center.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class HighMagicCircleRenderer implements BlockEntityRenderer<HighMagicCircleBlockEntity> {
    public HighMagicCircleRenderer(BlockEntityRendererProvider.Context context) {
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.HIGH_MAGIC_CIRCLE.get(), HighMagicCircleRenderer::new);
    }

    @Override
    public AABB getRenderBoundingBox(HighMagicCircleBlockEntity be) {
        double r = be.getTier() + 1.5;
        return new AABB(be.getBlockPos()).inflate(r, 2.0, r);
    }

    @Override
    public boolean shouldRenderOffScreen(HighMagicCircleBlockEntity be) {
        return true;
    }

    @Override
    public void render(
            HighMagicCircleBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay
    ) {
        int tier = be.getTier();
        int ringCount = tier * 2;
        float maxRadius = tier + 0.35F;
        float time = (be.getLevel() != null ? be.getLevel().getGameTime() % 24000L : 0L) + partialTick;
        float speedMult = be.isCrafting() ? 2.2F : 0.55F;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.02, 0.5);

        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        for (int i = 0; i < ringCount; i++) {
            float frac = (i + 1.0F) / ringCount;
            float radius = 0.55F + (maxRadius - 0.55F) * frac;
            float thickness = (i == ringCount - 1) ? 0.045F : 0.028F;
            float alpha = (i % 2 == 0) ? 0.92F : 0.72F;

            poseStack.pushPose();
            float dir = (i % 2 == 0) ? 1.0F : -1.0F;
            poseStack.mulPose(Axis.YP.rotationDegrees(time * speedMult * dir * (1.0F + (ringCount - i) * 0.10F)));
            Matrix4f mat = poseStack.last().pose();

            // Draw top-facing white concentric ring
            drawWhiteRing(mat, vc, radius, thickness, 48, alpha);

            // Sacred geometry inscribed star/polygon on outermost and middle rings
            if (i == ringCount - 1 || i == ringCount / 2 - 1) {
                int sides = 4 + tier * 2;
                int step = (sides >= 8) ? 3 : 2;
                for (int s = 0; s < sides; s++) {
                    float a0 = (float) (s * Math.PI * 2.0 / sides);
                    float a1 = (float) (((s + step) % sides) * Math.PI * 2.0 / sides);
                    drawQuadSegment(mat, vc,
                            Mth.cos(a0) * radius, Mth.sin(a0) * radius,
                            Mth.cos(a1) * radius, Mth.sin(a1) * radius,
                            0.016F, alpha * 0.75F);
                }
            }

            // Rune notches along even rings
            if (i % 2 == 0) {
                int notches = 4 + tier * 2;
                for (int n = 0; n < notches; n++) {
                    float a = (float) (n * Math.PI * 2.0 / notches);
                    float c = Mth.cos(a), s = Mth.sin(a);
                    drawQuadSegment(mat, vc, c * (radius - 0.09F), s * (radius - 0.09F),
                            c * (radius + 0.09F), s * (radius + 0.09F), 0.020F, alpha * 0.95F);
                }
            }
            poseStack.popPose();
        }
        poseStack.popPose();

        // Floating item preview / finished output in center
        ItemStack display = !be.getOutputItem().isEmpty() ? be.getOutputItem() : be.getTargetItem();
        if (!display.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.72 + Mth.sin(time * 0.08F) * 0.06F, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.2F));
            poseStack.scale(0.65F, 0.65F, 0.65F);
            Minecraft.getInstance().getItemRenderer().renderStatic(
                    display,
                    ItemDisplayContext.GROUND,
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    poseStack,
                    buffers,
                    be.getLevel(),
                    0
            );
            poseStack.popPose();
        }
    }

    private static void drawWhiteRing(Matrix4f mat, VertexConsumer vc, float radius, float thickness, int segments, float alpha) {
        float inner = Math.max(0.02F, radius - thickness);
        float outer = radius + thickness;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segments);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            // Counter-clockwise winding viewed from +Y so the top face is never culled
            vc.addVertex(mat, c0 * outer, 0, s0 * outer).setColor(1.0F, 1.0F, 1.0F, alpha);
            vc.addVertex(mat, c0 * inner, 0, s0 * inner).setColor(1.0F, 1.0F, 1.0F, alpha);
            vc.addVertex(mat, c1 * inner, 0, s1 * inner).setColor(1.0F, 1.0F, 1.0F, alpha);
            vc.addVertex(mat, c1 * outer, 0, s1 * outer).setColor(1.0F, 1.0F, 1.0F, alpha);
        }
    }

    private static void drawQuadSegment(Matrix4f mat, VertexConsumer vc, float x0, float z0, float x1, float z1, float halfW, float alpha) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4F) return;
        float nx = -dz / len * halfW;
        float nz = dx / len * halfW;
        // Counter-clockwise winding viewed from +Y so top face is rendered from above
        vc.addVertex(mat, x0 - nx, 0, z0 - nz).setColor(0.95F, 0.98F, 1.0F, alpha);
        vc.addVertex(mat, x0 + nx, 0, z0 + nz).setColor(0.95F, 0.98F, 1.0F, alpha);
        vc.addVertex(mat, x1 + nx, 0, z1 + nz).setColor(0.95F, 0.98F, 1.0F, alpha);
        vc.addVertex(mat, x1 - nx, 0, z1 - nz).setColor(0.95F, 0.98F, 1.0F, alpha);
    }
}
