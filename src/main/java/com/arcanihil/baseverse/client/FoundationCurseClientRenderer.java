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
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Renders cinematic 3D Foundation death animations around/across the cursed player.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class FoundationCurseClientRenderer {
    private static final List<EntityType<?>> MORPH_MOBS = List.of(
            EntityType.ZOMBIE,
            EntityType.SKELETON,
            EntityType.CREEPER,
            EntityType.ENDERMAN,
            EntityType.BLAZE,
            EntityType.IRON_GOLEM,
            EntityType.RAVAGER
    );
    private static final Map<EntityType<?>, Entity> ENTITY_CACHE = new HashMap<>();
    private static Level cachedEntityLevel;

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        ClientCurseState state = CurseClientHandler.get(player.getId());
        if (state == null) {
            return;
        }
        float progress = Mth.clamp((state.tick + event.getPartialTick()) / Math.max(1.0F, state.duration), 0.0F, 1.0F);
        float time = (player.level().getGameTime() % 24000L) + event.getPartialTick();

        if (state.foundation == Foundation.MAXIMUM) {
            event.setCanceled(true);
            renderMaximumTransformation(player, event.getPoseStack(), event.getMultiBufferSource(),
                    progress, time, event.getPartialTick(), event.getPackedLight());
        } else if (state.foundation == Foundation.SIN) {
            event.getPoseStack().pushPose();
            float sinkT = Mth.clamp((progress - 0.42F) / 0.58F, 0.0F, 1.0F);
            event.getPoseStack().translate(0.0, -(sinkT * sinkT * 1.55F), 0.0);
        } else if (state.foundation == Foundation.HOLINESS) {
            if (progress > 0.82F) {
                event.setCanceled(true);
                renderHolinessShields(event.getPoseStack(), event.getMultiBufferSource(), progress, time, event.getPackedLight());
            } else {
                float squish = Mth.clamp((progress - 0.25F) / 0.57F, 0.0F, 1.0F);
                float sxz = Mth.lerp(squish, 1.0F, 0.68F);
                float sy = Mth.lerp(squish, 1.0F, 0.48F);
                event.getPoseStack().pushPose();
                event.getPoseStack().translate(0.0, 0.45 * squish, 0.0);
                event.getPoseStack().scale(sxz, sy, sxz);
            }
        } else if (state.foundation == Foundation.NOTHINGNESS) {
            event.getPoseStack().pushPose();
            float fallT = Mth.clamp((progress - 0.35F) / 0.65F, 0.0F, 1.0F);
            event.getPoseStack().translate(0.0, -(fallT * fallT * 2.4F), 0.0);
            event.getPoseStack().mulPose(Axis.XP.rotationDegrees(fallT * 28.0F));
        } else if (state.foundation == Foundation.PRIMORDIAL) {
            event.getPoseStack().pushPose();
            if (progress < 0.33F) {
                // Phase 1: Legs give out, player drops down and tilts forward
                float kneelT = progress / 0.33F;
                event.getPoseStack().translate(0.0, -0.45F * kneelT, 0.0);
                event.getPoseStack().mulPose(Axis.XP.rotationDegrees(22.0F * kneelT));
                event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.9F) * 5.0F * kneelT));
            } else if (progress < 0.66F) {
                // Phase 2: Blinded, staggering side to side while sinking
                float blindT = (progress - 0.33F) / 0.33F;
                event.getPoseStack().translate(0.0, Mth.lerp(blindT, -0.45F, -0.78F), 0.0);
                event.getPoseStack().mulPose(Axis.YP.rotationDegrees(Mth.sin(time * 0.35F) * 28.0F));
                event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.55F) * 16.0F));
                event.getPoseStack().mulPose(Axis.XP.rotationDegrees(22.0F * (1.0F - blindT)));
            } else {
                // Phase 3: Struggling and drowning into the rising viscous Primordial ooze
                float drownT = (progress - 0.66F) / 0.34F;
                float struggle = Mth.sin(time * 0.85F) * 0.09F * (1.0F - drownT);
                event.getPoseStack().translate(0.0, Mth.lerp(drownT * drownT, -0.78F, -1.85F) + struggle, 0.0);
                event.getPoseStack().mulPose(Axis.XP.rotationDegrees(-35.0F * drownT));
                event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.7F) * 18.0F * (1.0F - drownT)));
            }
        }
    }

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
            case CREATION -> renderCreationEncasing(event.getPoseStack(), event.getMultiBufferSource(), progress, time, event.getPackedLight());
            case SIN -> {
                event.getPoseStack().popPose();
                renderSinChains(event.getPoseStack(), event.getMultiBufferSource(), progress, time, event.getPackedLight());
            }
            case HOLINESS -> {
                event.getPoseStack().popPose();
                renderHolinessShields(event.getPoseStack(), event.getMultiBufferSource(), progress, time, event.getPackedLight());
            }
            case NOTHINGNESS -> {
                event.getPoseStack().popPose();
                renderNothingnessVoid(event.getPoseStack(), event.getMultiBufferSource(), progress, time);
            }
            case PRIMORDIAL -> {
                event.getPoseStack().popPose();
                renderPrimordialPool(event.getPoseStack(), event.getMultiBufferSource(), progress, time);
            }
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

    private static void renderMaximumTransformation(Player player, PoseStack poseStack, MultiBufferSource buffer,
                                                    float progress, float time, float partialTick, int packedLight) {
        Level level = player.level();
        if (cachedEntityLevel != level) {
            ENTITY_CACHE.clear();
            cachedEntityLevel = level;
        }
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();

        if (progress < 0.625F) {
            // Phase 1: Rapidly cycle through mob forms
            int idx = ((int) (time / 4.0F)) % MORPH_MOBS.size();
            EntityType<?> mobType = MORPH_MOBS.get(idx);
            float scale = (mobType == EntityType.RAVAGER || mobType == EntityType.IRON_GOLEM) ? 0.68F : 0.95F;
            renderDummyEntity(dispatcher, level, mobType, poseStack, buffer, packedLight, partialTick,
                    0, 0, 0, player.yBodyRot, scale, time);
        } else {
            // Phase 2: Warden, Wither, and Ender Dragon simultaneously trying to fit inside the player
            float phaseT = (progress - 0.625F) / 0.375F;
            float pulse = 0.65F + 0.35F * Mth.sin(time * 1.9F) + phaseT * 0.25F;
            float shake = 0.14F * (0.5F + phaseT);

            renderDummyEntity(dispatcher, level, EntityType.WARDEN, poseStack, buffer, packedLight, partialTick,
                    Mth.sin(time * 2.3F) * shake, 0.0, Mth.cos(time * 2.1F) * shake,
                    player.yBodyRot, 0.68F * pulse, time);

            renderDummyEntity(dispatcher, level, EntityType.WITHER, poseStack, buffer, packedLight, partialTick,
                    Mth.cos(time * 2.7F) * shake, 0.25, Mth.sin(time * 2.5F) * shake,
                    player.yBodyRot + 120.0F, 0.62F * pulse, time);

            renderDummyEntity(dispatcher, level, EntityType.ENDER_DRAGON, poseStack, buffer, packedLight, partialTick,
                    Mth.sin(time * 3.1F) * shake, 0.45, Mth.cos(time * 2.9F) * shake,
                    player.yBodyRot + 240.0F, 0.26F * pulse, time);

            // Dark-green pressure cage struggling to contain the 3 bosses
            VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
            poseStack.pushPose();
            poseStack.translate(0.0, 1.0, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 7.0F));
            drawCubeWireframe(poseStack.last().pose(), vc, Vec3.ZERO, 1.15F + 0.18F * Mth.sin(time * 2.4F),
                    0.035F, 18, 175, 92, 210);
            poseStack.popPose();
        }
    }

    private static void renderDummyEntity(EntityRenderDispatcher dispatcher, Level level, EntityType<?> type,
                                          PoseStack poseStack, MultiBufferSource buffer, int packedLight, float partialTick,
                                          double ox, double oy, double oz, float yaw, float scale, float time) {
        Entity dummy = ENTITY_CACHE.computeIfAbsent(type, t -> t.create(level));
        if (dummy == null) {
            return;
        }
        dummy.tickCount = (int) time;
        poseStack.pushPose();
        try {
            poseStack.translate(ox, oy, oz);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(scale, scale, scale);
            dispatcher.render(dummy, 0.0, 0.0, 0.0, 0.0F, partialTick, poseStack, buffer, packedLight);
        } catch (Exception ignored) {
            // Keep client safe if a boss renderer expects server-only state
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderPrimordialPool(PoseStack poseStack, MultiBufferSource buffer,
                                             float progress, float time) {
        float poolT = Mth.clamp(progress / 0.75F, 0.08F, 1.0F);
        float radius = Mth.lerp(poolT, 0.45F, 1.85F);
        float surfaceY = progress < 0.33F ? 0.04F : Mth.lerp((progress - 0.33F) / 0.67F, 0.06F, 0.95F);

        // Rising thick dark-purple Primordial ooze surface
        VertexConsumer oozeVc = buffer.getBuffer(RenderType.debugQuads());
        poseStack.pushPose();
        poseStack.translate(0.0, surfaceY, 0.0);
        drawFilledDisc(poseStack.last().pose(), oozeVc, radius, 24, 58, 16, 94, 238);
        drawFilledDisc(poseStack.last().pose(), oozeVc, radius * 0.72F, 20, 92, 28, 145, 248);
        poseStack.popPose();

        // Swirling viscous ripples on the surface
        VertexConsumer lineVc = buffer.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(0.0, surfaceY + 0.015, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.5F));
        drawRing(poseStack.last().pose(), lineVc, radius * 0.96F, 0.045F, 24, 145, 56, 215, 210);
        drawRing(poseStack.last().pose(), lineVc, radius * 0.55F + 0.08F * Mth.sin(time * 0.4F), 0.032F, 20, 195, 115, 250, 180);
        poseStack.popPose();
    }

    private static void renderNothingnessVoid(PoseStack poseStack, MultiBufferSource buffer,
                                              float progress, float time) {
        float openT = Mth.clamp(progress / 0.45F, 0.08F, 1.0F);
        float eased = openT * (2.0F - openT);
        float radius = Mth.lerp(eased, 0.15F, 1.85F);

        // 1. Expanding pitch-black void opening under the player's feet
        VertexConsumer voidVc = buffer.getBuffer(RenderType.debugQuads());
        poseStack.pushPose();
        poseStack.translate(0.0, 0.025, 0.0);
        drawFilledDisc(poseStack.last().pose(), voidVc, radius, 24, 2, 4, 8, 252);
        poseStack.popPose();

        // 2. Aquamarine parting rift edge & radial fracture lines
        VertexConsumer lineVc = buffer.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(0.0, 0.035, 0.0);
        Matrix4f mat = poseStack.last().pose();
        drawRing(mat, lineVc, radius, 0.045F, 24, 92, 230, 204, 235);
        drawRing(mat, lineVc, radius * 0.72F, 0.025F, 20, 175, 255, 240, 170);

        for (int i = 0; i < 8; i++) {
            double ang = (i * Math.PI * 2.0 / 8.0) + time * 0.02;
            Vec3 inner = new Vec3(Math.cos(ang) * radius * 0.85, 0, Math.sin(ang) * radius * 0.85);
            Vec3 outer = new Vec3(Math.cos(ang) * (radius + 0.55F * eased), 0, Math.sin(ang) * (radius + 0.55F * eased));
            drawBeam(mat, lineVc, inner, outer, 0.024F, 92, 230, 204, 200);
        }
        poseStack.popPose();
    }

    private static void renderHolinessShields(PoseStack poseStack, MultiBufferSource buffer,
                                              float progress, float time, int packedLight) {
        float compressT = Mth.clamp(progress / 0.85F, 0.0F, 1.0F);
        float eased = compressT * compressT;
        float radius = Mth.lerp(eased, 2.25F, 0.48F);
        float spin = time * (2.5F + progress * 6.0F);

        // 8 large opaque outer shields + 4 angled shields compressing inward
        for (int i = 0; i < 8; i++) {
            float angle = (float) (i * Math.PI * 2.0 / 8.0) + (float) Math.toRadians(spin);
            renderSingleHolyShield(poseStack, buffer, angle, 0.0F, radius, 1.48F);
        }
        for (int i = 0; i < 4; i++) {
            float angle = (float) (i * Math.PI * 2.0 / 4.0) - (float) Math.toRadians(spin * 0.8F);
            float pitch = (i % 2 == 0) ? 48.0F : -48.0F;
            renderSingleHolyShield(poseStack, buffer, angle, pitch, radius * 0.95F, 1.32F);
        }

        // Compressing into Block of Holiness at the center
        if (progress > 0.50F) {
            float blockT = (progress - 0.50F) / 0.50F;
            float scale = Mth.lerp(blockT * blockT, 0.15F, 1.05F);
            poseStack.pushPose();
            poseStack.translate(0.0, 0.85, 0.0);
            poseStack.scale(scale, scale, scale);
            poseStack.translate(-0.5, -0.5, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    ModBlocks.FOUNDATION_HOLINESS.get().defaultBlockState(),
                    poseStack,
                    buffer,
                    packedLight,
                    OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY,
                    null
            );
            poseStack.popPose();
        }
    }

    private static void renderSingleHolyShield(PoseStack poseStack, MultiBufferSource buffer,
                                               float yawRad, float pitchDeg, float radius, float scale) {
        poseStack.pushPose();
        poseStack.translate(0.0, 0.95, 0.0);
        poseStack.mulPose(Axis.YP.rotation(-yawRad));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        poseStack.translate(0.0, 0.0, radius);
        poseStack.scale(scale, scale, scale);

        Matrix4f mat = poseStack.last().pose();
        VertexConsumer fillVc = buffer.getBuffer(RenderType.debugQuads());
        // Opaque double-sided golden-ivory shield body
        emitOpaqueQuadBothSides(mat, fillVc,
                -0.34F, 0.48F, 0.0F, 255, 215, 80,
                -0.28F, -0.22F, 0.0F, 235, 165, 25,
                0.28F, -0.22F, 0.0F, 235, 165, 25,
                0.34F, 0.48F, 0.0F, 255, 230, 120);
        emitOpaqueQuadBothSides(mat, fillVc,
                -0.28F, -0.22F, 0.0F, 235, 165, 25,
                0.0F, -0.54F, 0.0F, 255, 210, 65,
                0.28F, -0.22F, 0.0F, 235, 165, 25,
                -0.28F, -0.22F, 0.0F, 235, 165, 25);

        // Glowing golden-white rim & holy cross emblem
        VertexConsumer lineVc = buffer.getBuffer(RenderType.lightning());
        Vec3 tl = new Vec3(-0.34, 0.48, 0);
        Vec3 tr = new Vec3(0.34, 0.48, 0);
        Vec3 ml = new Vec3(-0.28, -0.22, 0);
        Vec3 mr = new Vec3(0.28, -0.22, 0);
        Vec3 tip = new Vec3(0.0, -0.54, 0);

        drawBeam(mat, lineVc, tl, tr, 0.028F, 255, 245, 175, 245);
        drawBeam(mat, lineVc, tr, mr, 0.028F, 255, 245, 175, 245);
        drawBeam(mat, lineVc, mr, tip, 0.028F, 255, 245, 175, 245);
        drawBeam(mat, lineVc, tip, ml, 0.028F, 255, 245, 175, 245);
        drawBeam(mat, lineVc, ml, tl, 0.028F, 255, 245, 175, 245);

        // Cross emblem (both sides)
        drawBeam(mat, lineVc, new Vec3(0, 0.32, 0.015), new Vec3(0, -0.30, 0.015), 0.022F, 255, 255, 230, 250);
        drawBeam(mat, lineVc, new Vec3(-0.20, 0.10, 0.015), new Vec3(0.20, 0.10, 0.015), 0.022F, 255, 255, 230, 250);
        drawBeam(mat, lineVc, new Vec3(0, 0.32, -0.015), new Vec3(0, -0.30, -0.015), 0.022F, 255, 255, 230, 250);
        drawBeam(mat, lineVc, new Vec3(-0.20, 0.10, -0.015), new Vec3(0.20, 0.10, -0.015), 0.022F, 255, 255, 230, 250);

        poseStack.popPose();
    }

    private static void emitOpaqueQuadBothSides(Matrix4f mat, VertexConsumer vc,
                                                float x1, float y1, float z1, int r1, int g1, int b1,
                                                float x2, float y2, float z2, int r2, int g2, int b2,
                                                float x3, float y3, float z3, int r3, int g3, int b3,
                                                float x4, float y4, float z4, int r4, int g4, int b4) {
        vc.addVertex(mat, x1, y1, z1).setColor(r1, g1, b1, 255);
        vc.addVertex(mat, x2, y2, z2).setColor(r2, g2, b2, 255);
        vc.addVertex(mat, x3, y3, z3).setColor(r3, g3, b3, 255);
        vc.addVertex(mat, x4, y4, z4).setColor(r4, g4, b4, 255);

        vc.addVertex(mat, x4, y4, z4).setColor(r4, g4, b4, 255);
        vc.addVertex(mat, x3, y3, z3).setColor(r3, g3, b3, 255);
        vc.addVertex(mat, x2, y2, z2).setColor(r2, g2, b2, 255);
        vc.addVertex(mat, x1, y1, z1).setColor(r1, g1, b1, 255);
    }

    private static void renderSinChains(PoseStack poseStack, MultiBufferSource buffer,
                                        float progress, float time, int packedLight) {
        float reach = Mth.clamp(progress / 0.38F, 0.0F, 1.0F);
        float sinkT = Mth.clamp((progress - 0.42F) / 0.58F, 0.0F, 1.0F);
        float targetY = Mth.lerp(sinkT * sinkT, 1.05F, -0.25F);
        float portalScale = Mth.clamp(progress / 0.22F, 0.05F, 1.0F);

        int chainCount = 6;
        // 1. Filled pitch-black portal disc on the ground
        VertexConsumer portalVc = buffer.getBuffer(RenderType.debugQuads());
        poseStack.pushPose();
        poseStack.translate(0.0, 0.02, 0.0);
        drawFilledDisc(poseStack.last().pose(), portalVc, 1.45F * portalScale, 24, 4, 2, 8, 242);
        drawFilledDisc(poseStack.last().pose(), portalVc, 1.05F * portalScale, 24, 18, 4, 28, 250);
        poseStack.popPose();

        // 2. Swirling hellish crimson-violet portal rim
        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();

        poseStack.pushPose();
        poseStack.translate(0.0, 0.035, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 3.0F));
        drawRing(poseStack.last().pose(), vc, 1.46F * portalScale, 0.055F, 24, 130, 32, 180, 230);
        drawRing(poseStack.last().pose(), vc, 1.18F * portalScale, 0.032F, 20, 185, 28, 62, 185);
        poseStack.popPose();

        // 6 chains rising out of the ground, latching onto the player and dragging them under
        for (int i = 0; i < chainCount; i++) {
            double angle = (i * Math.PI * 2.0 / chainCount) + 0.35;
            Vec3 groundAnchor = new Vec3(Math.cos(angle) * 1.35, -0.15, Math.sin(angle) * 1.35);
            Vec3 playerGrab = new Vec3(Math.cos(angle) * 0.28, targetY + ((i % 2 == 0) ? 0.2 : -0.15), Math.sin(angle) * 0.28);
            Vec3 currentTip = groundAnchor.lerp(playerGrab, reach);

            // Render actual 3D chain blocks along the vector
            int links = 4;
            for (int l = 0; l < links; l++) {
                double lt = (l + 0.5) / links;
                if (lt > reach) {
                    break;
                }
                Vec3 linkPos = groundAnchor.lerp(playerGrab, lt);
                poseStack.pushPose();
                poseStack.translate(linkPos.x, linkPos.y, linkPos.z);
                poseStack.mulPose(Axis.YP.rotation((float) -angle));
                poseStack.mulPose(Axis.ZP.rotationDegrees(42.0F));
                poseStack.scale(0.85F, 0.85F, 0.85F);
                poseStack.translate(-0.5, -0.5, -0.5);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                        Blocks.CHAIN.defaultBlockState(),
                        poseStack,
                        buffer,
                        packedLight,
                        OverlayTexture.NO_OVERLAY,
                        ModelData.EMPTY,
                        null
                );
                poseStack.popPose();
            }

            // Dark-violet shackle glow along each chain
            drawBeam(mat, vc, groundAnchor, currentTip, 0.032F, 72, 28, 108, 185);
        }
    }

    private static void renderCreationEncasing(PoseStack poseStack, MultiBufferSource buffer,
                                               float progress, float time, int packedLight) {
        // White crystalline blocks growing from feet upward to encase the player
        float cover = Mth.clamp(progress / 0.55F, 0.0F, 1.0F);
        float lowerScale = Mth.clamp(cover * 1.4F, 0.05F, 1.02F);
        float upperScale = Mth.clamp((cover - 0.35F) * 1.55F, 0.0F, 1.02F);

        renderCrystalShellBlock(poseStack, buffer, 0.5, lowerScale, packedLight);
        if (upperScale > 0.02F) {
            renderCrystalShellBlock(poseStack, buffer, 1.45, upperScale, packedLight);
        }

        // Expanding white crystal lattice rings around the player
        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(0.0, 0.95, 0.0);
        float ringR = 0.75F + progress * 0.9F;
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 4.0F));
        drawRing(poseStack.last().pose(), vc, ringR, 0.024F, 16, 255, 255, 255, 210);
        poseStack.popPose();
    }

    private static void renderCrystalShellBlock(PoseStack poseStack, MultiBufferSource buffer,
                                                double centerY, float scale, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0, centerY, 0.0);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                ModBlocks.FOUNDATION_CREATION.get().defaultBlockState(),
                poseStack,
                buffer,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY,
                null
        );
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

    private static void drawFilledDisc(Matrix4f mat, VertexConsumer vc, float radius, int sides,
                                       int r, int g, int b, int a) {
        for (int i = 0; i < sides; i++) {
            float a1 = (float) (i * Math.PI * 2.0 / sides);
            float a2 = (float) ((i + 1) * Math.PI * 2.0 / sides);
            float x1 = (float) (Math.cos(a1) * radius);
            float z1 = (float) (Math.sin(a1) * radius);
            float x2 = (float) (Math.cos(a2) * radius);
            float z2 = (float) (Math.sin(a2) * radius);

            vc.addVertex(mat, 0.0F, 0.0F, 0.0F).setColor(r, g, b, a);
            vc.addVertex(mat, x2, 0.0F, z2).setColor(r, g, b, a);
            vc.addVertex(mat, x1, 0.0F, z1).setColor(r, g, b, a);
            vc.addVertex(mat, 0.0F, 0.0F, 0.0F).setColor(r, g, b, a);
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
