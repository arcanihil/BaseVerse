package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.HighMagicPayloads.HighMagicCastPayload;
import com.arcanihil.baseverse.network.HighMagicPayloads.HighMagicImpactPayload;
import com.arcanihil.baseverse.network.HighMagicPayloads.HighMagicLaunchPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Renders cinematic 3D summoning circles, flying elemental spheres, and rotating Earth Dirt cubes.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class HighMagicClientRenderer {
    private static class ClientOrbAnim {
        final int castId;
        final int casterId;
        final int element;
        Vec3 pos;
        Vec3 prevPos;
        Vec3 velocity = Vec3.ZERO;
        boolean launched = false;
        final int castTicks;
        final int totalTicks;
        int age = 0;

        ClientOrbAnim(int castId, int casterId, int element, Vec3 pos, int castTicks, int totalTicks) {
            this.castId = castId;
            this.casterId = casterId;
            this.element = element;
            this.pos = pos;
            this.prevPos = pos;
            this.castTicks = castTicks;
            this.totalTicks = totalTicks;
        }
    }

    private static final List<ClientOrbAnim> ACTIVE_ORBS = new ArrayList<>();

    public static void handleCastPacket(HighMagicCastPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ACTIVE_ORBS.add(new ClientOrbAnim(
                payload.castId(),
                payload.casterId(),
                payload.elementOrdinal(),
                new Vec3(payload.x(), payload.y(), payload.z()),
                payload.castTicks(),
                payload.totalTicks()
        )));
    }

    public static void handleLaunchPacket(HighMagicLaunchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            for (ClientOrbAnim anim : ACTIVE_ORBS) {
                if (anim.castId == payload.castId()) {
                    anim.pos = new Vec3(payload.x(), payload.y(), payload.z());
                    anim.prevPos = anim.pos;
                    anim.velocity = new Vec3(payload.vx(), payload.vy(), payload.vz());
                    anim.launched = true;
                    break;
                }
            }
        });
    }

    public static void handleImpactPacket(HighMagicImpactPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ACTIVE_ORBS.removeIf(anim -> anim.castId == payload.castId()));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || ACTIVE_ORBS.isEmpty()) {
            return;
        }
        Iterator<ClientOrbAnim> it = ACTIVE_ORBS.iterator();
        while (it.hasNext()) {
            ClientOrbAnim anim = it.next();
            anim.age++;
            anim.prevPos = anim.pos;
            if (anim.launched) {
                anim.pos = anim.pos.add(anim.velocity);
            }
            if (anim.age >= anim.totalTicks) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ACTIVE_ORBS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        // Render Earth dirt cubes first (uses block renderer)
        for (ClientOrbAnim anim : ACTIVE_ORBS) {
            if (anim.element != 2) {
                continue;
            }
            float t = anim.age + pt;
            Vec3 renderPos = anim.prevPos.lerp(anim.pos, pt);
            float scale = anim.launched ? 0.62F : (0.18F + 0.44F * Mth.clamp(t / anim.castTicks, 0.0F, 1.0F));

            poseStack.pushPose();
            poseStack.translate(renderPos.x - cam.x, renderPos.y - cam.y, renderPos.z - cam.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 7.5F));
            poseStack.mulPose(Axis.XP.rotationDegrees(t * 4.5F));
            poseStack.scale(scale, scale, scale);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            mc.getBlockRenderer().renderSingleBlock(
                    Blocks.DIRT.defaultBlockState(),
                    poseStack,
                    buffers,
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY,
                    null
            );
            poseStack.popPose();
        }
        buffers.endBatch();

        // Render glowing magic circles, spheres & orbital rings
        VertexConsumer consumer = buffers.getBuffer(RenderType.lightning());
        for (ClientOrbAnim anim : ACTIVE_ORBS) {
            float t = anim.age + pt;
            Vec3 renderPos = anim.prevPos.lerp(anim.pos, pt);
            float[] core = getCoreColor(anim.element);
            float[] aura = getAuraColor(anim.element);

            poseStack.pushPose();
            poseStack.translate(renderPos.x - cam.x, renderPos.y - cam.y, renderPos.z - cam.z);

            if (!anim.launched && t < anim.castTicks) {
                float p = Mth.clamp(t / (float) anim.castTicks, 0.0F, 1.0F);
                float ease = 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(t * 9.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(72.0F));
                drawGlowingRing(poseStack.last().pose(), consumer, 1.30F * ease, 0.06F, 24, aura[0], aura[1], aura[2], 0.75F * p);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(-t * 14.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(58.0F));
                drawGlowingRing(poseStack.last().pose(), consumer, 0.90F * ease, 0.045F, 20, core[0], core[1], core[2], 0.85F * p);
                poseStack.popPose();

                if (anim.element != 2) {
                    drawSphere(poseStack.last().pose(), consumer, 0.12F + 0.22F * p, 10, 14, core[0], core[1], core[2], 0.85F);
                }
            } else {
                float life = Math.max(0.0F, t - anim.castTicks);
                float burst = Math.max(0.0F, 1.0F - life / 10.0F);

                if (burst > 0.01F) {
                    poseStack.pushPose();
                    poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                    float waveR = 0.4F + (1.0F - burst) * 1.8F;
                    drawGlowingRing(poseStack.last().pose(), consumer, waveR, 0.07F * burst, 24, core[0], core[1], core[2], burst * 0.85F);
                    poseStack.popPose();
                }

                if (anim.element != 2) {
                    float pulse = 1.0F + Mth.sin(life * 0.22F) * 0.06F;
                    drawSphere(poseStack.last().pose(), consumer, 0.32F * pulse, 12, 18, core[0], core[1], core[2], 0.94F);
                    drawSphere(poseStack.last().pose(), consumer, 0.44F * pulse, 12, 18, aura[0], aura[1], aura[2], 0.44F);
                }

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(life * 6.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(62.0F));
                drawGlowingRing(poseStack.last().pose(), consumer, 0.62F, 0.030F, 22, aura[0], aura[1], aura[2], 0.78F);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(-life * 8.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(55.0F));
                drawGlowingRing(poseStack.last().pose(), consumer, 0.54F, 0.025F, 22, core[0], core[1], core[2], 0.68F);
                poseStack.popPose();
            }

            poseStack.popPose();
        }

        buffers.endBatch(RenderType.lightning());
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || ACTIVE_ORBS.isEmpty()) {
            return;
        }

        int playerId = mc.player.getId();
        ClientOrbAnim own = null;
        for (ClientOrbAnim anim : ACTIVE_ORBS) {
            if (anim.casterId == playerId && anim.age < anim.castTicks + 12) {
                own = anim;
                break;
            }
        }
        if (own == null) {
            return;
        }

        float t = own.age + event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float intensity = t < own.castTicks
                ? (t / own.castTicks) * 0.25F
                : Math.max(0.0F, 1.0F - (t - own.castTicks) / 12.0F) * 0.45F;

        int alpha = Math.min(120, Math.round(intensity * 255.0F));
        if (alpha <= 2) {
            return;
        }

        int rgb = switch (own.element) {
            case 0 -> 0x0EA5E9;
            case 1 -> 0xF97316;
            case 2 -> 0x22C55E;
            case 3 -> 0x7DD3FC;
            default -> 0xE2E8F0;
        };
        int edgeColor = (alpha << 24) | rgb;

        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fillGradient(0, 0, w, 18, edgeColor, 0x00000000);
        g.fillGradient(0, h - 18, w, h, 0x00000000, edgeColor);
    }

    private static float[] getCoreColor(int element) {
        return switch (element) {
            case 0 -> new float[]{0.45F, 0.92F, 1.00F};
            case 1 -> new float[]{1.00F, 0.88F, 0.35F};
            case 2 -> new float[]{0.62F, 0.88F, 0.38F};
            case 3 -> new float[]{0.80F, 0.96F, 1.00F};
            default -> new float[]{0.95F, 0.98F, 1.00F};
        };
    }

    private static float[] getAuraColor(int element) {
        return switch (element) {
            case 0 -> new float[]{0.08F, 0.48F, 0.96F};
            case 1 -> new float[]{0.96F, 0.28F, 0.05F};
            case 2 -> new float[]{0.72F, 0.50F, 0.22F};
            case 3 -> new float[]{0.32F, 0.78F, 0.98F};
            default -> new float[]{0.68F, 0.84F, 0.95F};
        };
    }

    private static void drawGlowingRing(
            Matrix4f mat,
            VertexConsumer vc,
            float radius,
            float thickness,
            int segments,
            float r,
            float g,
            float b,
            float a
    ) {
        float inner = Math.max(0.01F, radius - thickness);
        float outer = radius + thickness;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segments);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            vc.addVertex(mat, c0 * inner, 0, s0 * inner).setColor(r, g, b, a);
            vc.addVertex(mat, c0 * outer, 0, s0 * outer).setColor(r, g, b, a);
            vc.addVertex(mat, c1 * outer, 0, s1 * outer).setColor(r, g, b, a);
            vc.addVertex(mat, c1 * inner, 0, s1 * inner).setColor(r, g, b, a);
        }
    }

    private static void drawSphere(
            Matrix4f mat,
            VertexConsumer vc,
            float radius,
            int stacks,
            int slices,
            float r,
            float g,
            float b,
            float a
    ) {
        for (int i = 0; i < stacks; i++) {
            float phi0 = (float) (Math.PI * i / stacks - Math.PI / 2.0);
            float phi1 = (float) (Math.PI * (i + 1) / stacks - Math.PI / 2.0);
            float y0 = Mth.sin(phi0) * radius;
            float y1 = Mth.sin(phi1) * radius;
            float r0 = Mth.cos(phi0) * radius;
            float r1 = Mth.cos(phi1) * radius;

            for (int j = 0; j < slices; j++) {
                float theta0 = (float) (2.0 * Math.PI * j / slices);
                float theta1 = (float) (2.0 * Math.PI * (j + 1) / slices);
                float c0 = Mth.cos(theta0), s0 = Mth.sin(theta0);
                float c1 = Mth.cos(theta1), s1 = Mth.sin(theta1);

                vc.addVertex(mat, c0 * r0, y0, s0 * r0).setColor(r, g, b, a);
                vc.addVertex(mat, c0 * r1, y1, s0 * r1).setColor(r, g, b, a);
                vc.addVertex(mat, c1 * r1, y1, s1 * r1).setColor(r, g, b, a);
                vc.addVertex(mat, c1 * r0, y0, s1 * r0).setColor(r, g, b, a);
            }
        }
    }
}
