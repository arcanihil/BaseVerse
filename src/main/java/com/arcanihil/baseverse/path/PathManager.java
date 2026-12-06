package com.arcanihil.baseverse.path;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.magic.MagicEssenceData;
import com.arcanihil.baseverse.network.MagicPayloads.SyncMagicEssencePayload;
import com.arcanihil.baseverse.network.PathPayloads.SyncPathPayload;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-side manager for reading, setting, syncing, and granting advancements for a player's StudyPath.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class PathManager {
    public static StudyPath getPath(ServerPlayer player) {
        return player.getData(ModAttachments.STUDY_PATH.get());
    }

    public static void setPath(ServerPlayer player, StudyPath path, boolean notify) {
        player.setData(ModAttachments.STUDY_PATH.get(), path);
        syncToClient(player);

        if (path == StudyPath.NONE) {
            revokeAllPathAdvancements(player);
            return;
        }

        grantPathAdvancement(player, path);
        if (notify) {
            player.sendSystemMessage(Component.translatable(
                    "message.baseverse.path_selected",
                    path.getDisplayName(),
                    path.getEmpireName()
            ));
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.85F, 1.0F);
        }
    }

    private static void revokeAllPathAdvancements(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        for (StudyPath p : StudyPath.values()) {
            if (p == StudyPath.NONE) {
                continue;
            }
            ResourceLocation advId = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "path/" + p.getId());
            AdvancementHolder holder = server.getAdvancements().get(advId);
            if (holder == null) {
                continue;
            }
            AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
            for (String criterion : progress.getCompletedCriteria()) {
                player.getAdvancements().revoke(holder, criterion);
            }
        }
    }

    public static void syncToClient(ServerPlayer player) {
        StudyPath path = getPath(player);
        PacketDistributor.sendToPlayer(player, new SyncPathPayload(path.getOrdinalId()));
        MagicEssenceData essence = player.getData(ModAttachments.MAGIC_ESSENCE.get());
        PacketDistributor.sendToPlayer(player, new SyncMagicEssencePayload(essence));
    }

    private static void grantPathAdvancement(ServerPlayer player, StudyPath path) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        ResourceLocation advId = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "path/" + path.getId());
        AdvancementHolder holder = server.getAdvancements().get(advId);
        if (holder == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        if (!progress.isDone()) {
            for (String criterion : progress.getRemainingCriteria()) {
                player.getAdvancements().award(holder, criterion);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncToClient(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncToClient(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncToClient(player);
        }
    }
}
