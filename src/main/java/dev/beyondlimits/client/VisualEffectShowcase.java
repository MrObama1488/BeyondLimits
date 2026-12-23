package dev.beyondlimits.client;

import dev.beyondlimits.vfx.core.VfxSceneStartEvent;
import dev.beyondlimits.vfx.network.VfxNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative trigger for the cosmetic Effect Console showcase.
 *
 * The server selects the scene, world origin, seed and audience. Each receiving client
 * renders its own particles locally; the server never streams per-particle updates.
 */
public final class VisualEffectShowcase {
    private static final double VIEW_DISTANCE = 56.0D;

    private VisualEffectShowcase() {}

    public static void play(ServerLevel level, BlockPos consolePos, int profile) {
        if (level == null || consolePos == null) return;

        BlockPos origin = consolePos.immutable();
        int safeProfile = Math.max(0, Math.min(2, profile));
        double x = origin.getX() + 0.5D;
        double y = origin.getY() + 1.15D;
        double z = origin.getZ() + 0.5D;

        VfxSceneStartEvent scene = new VfxSceneStartEvent(
                "showcase_" + safeProfile,
                level.dimension().location().toString(),
                x,
                y,
                z,
                level.getRandom().nextLong(),
                level.getGameTime()
        );

        double maxDistanceSqr = VIEW_DISTANCE * VIEW_DISTANCE;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= maxDistanceSqr) {
                VfxNetwork.sendToPlayer(player, scene);
            }
        }
    }
}
