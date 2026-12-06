package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.network.PathPayloads.SyncPathPayload;
import com.arcanihil.baseverse.path.StudyPath;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-side state and screen opener for StudyPath progression.
 */
public class PathClientHandler {
    private static StudyPath currentPath = StudyPath.NONE;

    public static StudyPath getCurrentPath() {
        return currentPath;
    }

    public static void handleSyncPath(SyncPathPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            StudyPath[] values = StudyPath.values();
            if (payload.pathOrdinal() >= 0 && payload.pathOrdinal() < values.length) {
                currentPath = values[payload.pathOrdinal()];
            }
        });
    }

    public static void openPathSelectionScreen() {
        Minecraft.getInstance().setScreen(new PathSelectionScreen(currentPath));
    }
}
