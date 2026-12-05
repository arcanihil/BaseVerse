package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.foundation.Foundation;
import com.arcanihil.baseverse.network.CursePayloads.CurseSyncPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks active Foundation death-curse animations on the client and switches
 * the local player's camera to third-person during the animation.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class CurseClientHandler {
    public static class ClientCurseState {
        public final Foundation foundation;
        public int tick;
        public final int duration;

        public ClientCurseState(Foundation foundation, int tick, int duration) {
            this.foundation = foundation;
            this.tick = tick;
            this.duration = duration;
        }
    }

    private static final Map<Integer, ClientCurseState> ACTIVE = new ConcurrentHashMap<>();
    @Nullable
    private static CameraType savedCameraType;

    public static void handleCurseSync(CurseSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            boolean isLocalPlayer = mc.player != null && mc.player.getId() == payload.entityId();

            if (payload.foundationOrdinal() < 0) {
                ACTIVE.remove(payload.entityId());
                if (isLocalPlayer && savedCameraType != null) {
                    mc.options.setCameraType(savedCameraType);
                    savedCameraType = null;
                }
                return;
            }

            Foundation[] values = Foundation.values();
            if (payload.foundationOrdinal() < values.length) {
                ACTIVE.put(payload.entityId(), new ClientCurseState(
                        values[payload.foundationOrdinal()],
                        payload.tick(),
                        payload.duration()
                ));
                if (isLocalPlayer && savedCameraType == null && values[payload.foundationOrdinal()] != Foundation.SYMMETRY) {
                    CameraType current = mc.options.getCameraType();
                    if (current == CameraType.FIRST_PERSON) {
                        savedCameraType = current;
                        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    }
                }
            }
        });
    }

    @Nullable
    public static ClientCurseState get(int entityId) {
        return ACTIVE.get(entityId);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().player == null) {
            ACTIVE.clear();
            savedCameraType = null;
            return;
        }
        ACTIVE.values().forEach(state -> {
            if (state.tick < state.duration) {
                state.tick++;
            }
        });
    }
}
