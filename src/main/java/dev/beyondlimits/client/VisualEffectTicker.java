package dev.beyondlimits.client;

import dev.beyondlimits.BeyondLimits;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Advances cosmetic showcase scenes on the logical server. */
@EventBusSubscriber(modid = BeyondLimits.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class VisualEffectTicker {
    private VisualEffectTicker() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        VisualEffectShowcase.tick(event.getServer());
    }
}
