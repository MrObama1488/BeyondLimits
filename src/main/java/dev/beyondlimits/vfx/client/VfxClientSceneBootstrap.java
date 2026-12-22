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
    /** Shared timing contract used to keep the plume and crown surfaces vertically aligned. */
    public static final int SMOKE_COLUMN_START_TICK = 30;
    public static final int SMOKE_COLUMN_DURATION_TICKS = 42;

    private VfxClientSceneBootstrap() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            VfxTimeline showcaseTimeline = new VfxTimeline(List.of(
                    new VfxPhase("charge", 0, 14),
                    new VfxPhase("pulse", 13, 30),
                    new VfxPhase("core_bloom", 13, 12),
                    new VfxPhase("fireball", 14, 24),
                    new VfxPhase("shockwave", 14, 30),
                    new VfxPhase("dust_wall", 18, 34),
                    new VfxPhase("spiral", 18, 40),
                    new VfxPhase("smoke_column", SMOKE_COLUMN_START_TICK, SMOKE_COLUMN_DURATION_TICKS),
                    new VfxPhase("mushroom_cap", 32, 40),
                    new VfxPhase("crown", 43, 29)
            ));
            for (int profile = 0; profile <= 2; profile++) {
                VfxClientRuntime.registerScene(new VfxSceneDefinition(
                        "showcase_" + profile, showcaseTimeline));
            }
            VfxClientRuntime.freezeRegistry();
        });
    }
}
