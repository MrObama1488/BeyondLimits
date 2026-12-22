package dev.beyondlimits.vfx.client;

import dev.beyondlimits.BeyondLimits;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Client-only tick adapter that advances scenes and submits their visual layers. */
@EventBusSubscriber(modid = BeyondLimits.MOD_ID, value = Dist.CLIENT)
public final class VfxClientTickHandler {
    private static net.minecraft.client.multiplayer.ClientLevel activeLevel;

    private VfxClientTickHandler() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != activeLevel) {
            VfxClientRuntime.reset();
            VfxGpuGeometryRenderer.clear();
            activeLevel = minecraft.level;
        }
        if (minecraft.level == null || minecraft.isPaused()) return;

        VfxClientParticleRenderer.beginFrame(VfxClientRuntime.quality(), minecraft.getFrameTimeNs());
        java.util.List<VfxClientSceneRunner.SceneFrame> frames =
                VfxClientRuntime.collectFrames(minecraft.level.getGameTime());
        VfxGpuGeometryRenderer.setFrames(frames);
        VfxCameraFeedback.update(frames, minecraft.player);
        for (VfxClientSceneRunner.SceneFrame frame : frames) {
            VfxClientParticleRenderer.render(minecraft, frame);
        }
    }
}
