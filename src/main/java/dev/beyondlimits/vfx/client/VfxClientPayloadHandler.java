package dev.beyondlimits.vfx.client;

import dev.beyondlimits.vfx.network.VfxSceneStartPayload;
import net.minecraft.client.Minecraft;

/** Client-only payload bridge. Loaded through DistExecutor from the common network handler. */
public final class VfxClientPayloadHandler {
    private VfxClientPayloadHandler() {}

    public static void handle(VfxSceneStartPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;

        String currentDimension = minecraft.level.dimension().location().toString();
        VfxClientRuntime.accept(payload, currentDimension);
    }
}
