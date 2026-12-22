package dev.beyondlimits.vfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.List;

/**
 * Small, distance-aware camera impulses for cinematic VFX.
 *
 * The effect is cosmetic, bounded, and only active in first person. It never
 * changes player rotation, movement, input, or gameplay state.
 */
@EventBusSubscriber(modid = dev.beyondlimits.BeyondLimits.MOD_ID, value = Dist.CLIENT)
public final class VfxCameraFeedback {
    private static float previousYaw;
    private static float previousPitch;
    private static float previousRoll;
    private static float yaw;
    private static float pitch;
    private static float roll;

    private VfxCameraFeedback() {}

    /** Samples all active scenes once per client tick and combines their impulses. */
    public static void update(
            List<VfxClientSceneRunner.SceneFrame> frames, Player player) {
        previousYaw = yaw;
        previousPitch = pitch;
        previousRoll = roll;
        yaw = pitch = roll = 0.0F;

        if (frames == null || frames.isEmpty() || player == null) return;

        double sumYaw = 0.0D;
        double sumPitch = 0.0D;
        double sumRoll = 0.0D;
        for (VfxClientSceneRunner.SceneFrame frame : frames) {
            double distanceSqr = player.distanceToSqr(frame.x(), frame.y(), frame.z());
            if (distanceSqr >= 48.0D * 48.0D) continue;

            double distanceFactor = 1.0D - Math.sqrt(distanceSqr) / 48.0D;
            double progress = Math.max(0.0D, Math.min(1.0D, frame.progress()));
            double envelope = switch (frame.phaseId()) {
                case "shockwave" -> Math.exp(-progress * 5.0D) * 1.15D;
                case "core_bloom" -> Math.exp(-progress * 7.0D) * 0.62D;
                case "pulse" -> Math.exp(-progress * 5.5D) * 0.28D;
                case "fireball" -> Math.sin(Math.PI * progress) * 0.22D;
                default -> 0.0D;
            };
            if (envelope <= 0.0005D) continue;

            double time = frame.elapsedTicks();
            double phase = (frame.deterministicSeed() & 0xFFFFL) * 0.00017D;
            double strength = envelope * distanceFactor;
            sumYaw += Math.sin(time * 1.71D + phase) * strength * 0.38D;
            sumPitch += Math.cos(time * 1.93D + phase * 1.3D) * strength * 0.62D;
            sumRoll += Math.sin(time * 1.37D + phase * 0.7D) * strength * 0.48D;
        }

        // Hard caps keep overlapping scenes from producing uncomfortable camera motion.
        yaw = (float) clamp(sumYaw, -0.75D, 0.75D);
        pitch = (float) clamp(sumPitch, -1.35D, 1.35D);
        roll = (float) clamp(sumRoll, -0.9D, 0.9D);
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson()) return;

        float partial = (float) Math.max(0.0D, Math.min(1.0D, event.getPartialTick()));
        event.setYaw(event.getYaw() + lerp(previousYaw, yaw, partial));
        event.setPitch(event.getPitch() + lerp(previousPitch, pitch, partial));
        event.setRoll(event.getRoll() + lerp(previousRoll, roll, partial));
    }

    private static float lerp(float from, float to, float partial) {
        return from + (to - from) * partial;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
