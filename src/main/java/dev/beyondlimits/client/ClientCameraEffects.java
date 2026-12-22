package dev.beyondlimits.client;

import dev.beyondlimits.BeyondLimits;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Local-only camera response to synchronized, cosmetic showcase impacts.
 * The effect changes camera angles only; it does not affect player movement.
 */
@EventBusSubscriber(modid = BeyondLimits.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ClientCameraEffects {
    private static int ticksRemaining;
    private static int totalTicks;
    private static int elapsedTicks;
    private static float intensity;

    private ClientCameraEffects() {
    }

    public static void trigger(float nextIntensity, int durationTicks) {
        intensity = Math.max(intensity, Math.max(0.0F, Math.min(2.0F, nextIntensity)));
        totalTicks = Math.max(totalTicks, Math.max(1, Math.min(60, durationTicks)));
        ticksRemaining = Math.max(ticksRemaining, durationTicks);
        elapsedTicks = 0;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (ticksRemaining > 0) {
            ticksRemaining--;
            elapsedTicks++;
        } else {
            totalTicks = 0;
            elapsedTicks = 0;
            intensity = 0.0F;
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (ticksRemaining <= 0 || totalTicks <= 0) {
            return;
        }

        float envelope = ticksRemaining / (float) totalTicks;
        float amplitude = intensity * envelope;
        double time = elapsedTicks;

        float horizontal = (float) (Math.sin(time * 1.73) + 0.35 * Math.sin(time * 3.91));
        float vertical = (float) (Math.cos(time * 2.17) + 0.25 * Math.sin(time * 4.63));
        float roll = (float) (Math.sin(time * 1.41) + 0.2 * Math.cos(time * 3.37));

        event.setYaw(event.getYaw() + horizontal * amplitude * 0.30F);
        event.setPitch(event.getPitch() + vertical * amplitude * 0.42F);
        event.setRoll(event.getRoll() + roll * amplitude * 0.18F);
    }
}
