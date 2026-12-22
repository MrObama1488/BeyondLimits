package dev.beyondlimits.gameplay;

import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.vfx.core.VfxSceneStartEvent;
import dev.beyondlimits.vfx.network.VfxNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Gameplay adapter between authoritative world interactions and the shared VFX runtime.
 * It validates and dispatches scene events but never owns rendering or scene simulation.
 */
public final class VfxGameplayTrigger {
    private static final double AUDIENCE_RADIUS = 56.0D;
    private static final double AUDIENCE_RADIUS_SQUARED =
            AUDIENCE_RADIUS * AUDIENCE_RADIUS;

    private VfxGameplayTrigger() {
    }

    /**
     * Starts the registered console showcase for nearby players in this dimension.
     *
     * @return true when at least one player received the scene-start event
     */
    public static boolean startConsoleShowcase(
            ServerLevel level, BlockPos consolePos, int profile
    ) {
        if (level == null || consolePos == null || !level.hasChunkAt(consolePos)) {
            return false;
        }
        if (!level.getBlockState(consolePos).is(ModBlocks.EFFECT_CONSOLE.get())) {
            return false;
        }

        int safeProfile = Math.max(0, Math.min(2, profile));
        String dimensionId = level.dimension().location().toString();
        VfxSceneStartEvent event = new VfxSceneStartEvent(
                "showcase_" + safeProfile,
                dimensionId,
                consolePos.getX() + 0.5D,
                consolePos.getY() + 1.0D,
                consolePos.getZ() + 0.5D,
                level.getRandom().nextLong(),
                level.getGameTime()
        );

        int recipients = 0;
        for (ServerPlayer candidate : level.players()) {
            if (candidate.distanceToSqr(
                    event.x(), event.y(), event.z()) > AUDIENCE_RADIUS_SQUARED) {
                continue;
            }
            VfxNetwork.sendToPlayer(candidate, event);
            recipients++;
        }
        return recipients > 0;
    }
}
