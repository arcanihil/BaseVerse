package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.block.foundation.ModBlockEntities;
import com.arcanihil.baseverse.magic.MagicTableBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/**
 * Renders the Enchanted Book floating above the Magic Table and glowing arcane threads
 * as the player concentrates their will on it.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class MagicTableRenderer implements BlockEntityRenderer<MagicTableBlockEntity> {
    public MagicTableRenderer(BlockEntityRendererProvider.Context context) {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.MAGIC_TABLE.get(), MagicTableRenderer::new);
    }

    @Override
    public void render(MagicTableBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemStack book = be.getBook();
        if (book.isEmpty() || be.getLevel() == null) {
            return;
        }

        float time = (be.getLevel().getGameTime() % 24000L) + partialTick;
        float progress = Mth.clamp(be.getConcentration() / (float) MagicTableBlockEntity.MAX_CONCENTRATION, 0.0F, 1.0F);
        float bob = Mth.sin(time * 0.08F) * 0.04F + progress * 0.16F;

        poseStack.pushPose();
        poseStack.translate(0.5, 1.18 + bob, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (1.8F + progress * 10.0F)));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F * (1.0F - progress * 0.5F)));
        poseStack.scale(0.65F, 0.65F, 0.65F);

        Minecraft.getInstance().getItemRenderer().renderStatic(
                book,
                ItemDisplayContext.FIXED,
                packedLight,
                packedOverlay,
                poseStack,
                buffer,
                be.getLevel(),
                0
        );
        poseStack.popPose();

        // Glowing purple concentration ring above the table
        if (progress > 0.01F) {
            VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
            poseStack.pushPose();
            poseStack.translate(0.5, 1.03, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(-time * 5.0F));
            Matrix4f mat = poseStack.last().pose();
            float r = 0.35F + 0.15F * progress;
            int sides = 16;
            for (int i = 0; i < sides; i++) {
                float a1 = (float) (i * Math.PI * 2.0 / sides);
                float a2 = (float) ((i + 1) * Math.PI * 2.0 / sides);
                float x1 = Mth.cos(a1) * r;
                float z1 = Mth.sin(a1) * r;
                float x2 = Mth.cos(a2) * r;
                float z2 = Mth.sin(a2) * r;
                vc.addVertex(mat, x1, 0.0F, z1).setColor(168, 85, 247, 210);
                vc.addVertex(mat, x2, 0.0F, z2).setColor(168, 85, 247, 210);
                vc.addVertex(mat, x2, 0.04F, z2).setColor(232, 121, 249, 210);
                vc.addVertex(mat, x1, 0.04F, z1).setColor(232, 121, 249, 210);
            }
            poseStack.popPose();
        }
    }
}
