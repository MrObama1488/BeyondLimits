package dev.beyondlimits.vfx.client;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.vfx.core.VfxPhase;
import dev.beyondlimits.vfx.core.VfxSceneDefinition;
import dev.beyondlimits.vfx.core.VfxTimeline;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.List;

/** Installs the built-in showcase timeline before the client accepts scene packets. */
@EventBusSubscriber(
        modid = BeyondLimits.MOD_ID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class VfxClientSceneBootstrap {
    private VfxClientSceneBootstrap() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            VfxClientRuntime.registerScene(new VfxSceneDefinition(
                    "showcase",
                    new VfxTimeline(List.of(
                            new VfxPhase("charge", 0, 14),
                            new VfxPhase("pulse", 13, 30),
                            new VfxPhase("spiral", 18, 40),
                            new VfxPhase("crown", 43, 29)
                    ))
            ));
            VfxClientRuntime.freezeRegistry();
        });
    }
}
