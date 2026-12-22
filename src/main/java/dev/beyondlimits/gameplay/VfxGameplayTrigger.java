package dev.beyondlimits.gameplay;

import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.structure.GeometryProfile;
import dev.beyondlimits.structure.SavedStructureData;
import dev.beyondlimits.structure.StructureRequirements;
import dev.beyondlimits.structure.StructureScanResult;
import dev.beyondlimits.structure.StructureValidator;
import dev.beyondlimits.vfx.core.VfxSceneStartEvent;
import dev.beyondlimits.vfx.network.VfxNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * Gameplay adapter between authoritative machine state and the shared VFX runtime.
 * It validates a saved machine structure before dispatching a scene event.
 * Rendering, scene simulation and client quality selection remain VFX-owned.
 */
public final class VfxGameplayTrigger {
    private static final double AUDIENCE_RADIUS = 56.0D;
    private static final double AUDIENCE_RADIUS_SQUARED =
            AUDIENCE_RADIUS * AUDIENCE_RADIUS;

    private VfxGameplayTrigger() {
    }

    /**
     * Revalidates the console's saved machine bounds without loading chunks, then
     * starts the registered showcase for nearby players in the same dimension.
     */
    public static StartResult startConsoleShowcase(
            ServerLevel level, BlockPos consolePos, int profile
    ) {
        if (level == null || consolePos == null || !level.hasChunkAt(consolePos)) {
            return StartResult.UNLOADED_OR_INVALID_ORIGIN;
        }
        if (!level.getBlockState(consolePos).is(ModBlocks.EFFECT_CONSOLE.get())) {
            return StartResult.INVALID_CONSOLE;
        }

        String dimensionId = level.dimension().location().toString();
        SavedStructureData.LastScan savedScan =
                SavedStructureData.get(level).getScanContaining(dimensionId, consolePos);
        if (savedScan == null) {
            return StartResult.NO_SAVED_STRUCTURE;
        }

        Optional<GeometryProfile> parsedProfile = parseProfile(savedScan.profile());
        if (parsedProfile.isEmpty()) {
            return StartResult.UNKNOWN_STRUCTURE_PROFILE;
        }

        GeometryProfile geometry = parsedProfile.get();
        StructureRequirements requirements = geometry == GeometryProfile.SOLID_CUBOID
                ? StructureRequirements.inCasing(ModBlocks.EFFECT_CONSOLE.get(), 1)
                : StructureRequirements.inInterior(ModBlocks.EFFECT_CONSOLE.get(), 1);

        BlockPos min = savedScan.minPos();
        BlockPos max = savedScan.maxPos();
        StructureScanResult validation = StructureValidator.scan(
                level, min, max, geometry, requirements
        );
        if (!validation.valid()) {
            return "unloaded_chunk".equals(validation.reason())
                    ? StartResult.UNLOADED_STRUCTURE_CHUNK
                    : StartResult.STRUCTURE_INVALID;
        }

        int safeProfile = Math.max(0, Math.min(2, profile));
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
            if (candidate.distanceToSqr(event.x(), event.y(), event.z())
                    > AUDIENCE_RADIUS_SQUARED) {
                continue;
            }
            VfxNetwork.sendToPlayer(candidate, event);
            recipients++;
        }
        return recipients > 0 ? StartResult.STARTED : StartResult.NO_RECIPIENTS;
    }

    private static Optional<GeometryProfile> parseProfile(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(GeometryProfile.valueOf(name));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    public enum StartResult {
        STARTED("message.beyondlimits.preview_started"),
        NO_SAVED_STRUCTURE("message.beyondlimits.preview_no_structure"),
        UNLOADED_OR_INVALID_ORIGIN("message.beyondlimits.preview_failed"),
        INVALID_CONSOLE("message.beyondlimits.preview_failed"),
        UNKNOWN_STRUCTURE_PROFILE("message.beyondlimits.preview_unknown_profile"),
        UNLOADED_STRUCTURE_CHUNK("message.beyondlimits.preview_unloaded"),
        STRUCTURE_INVALID("message.beyondlimits.preview_invalid_structure"),
        NO_RECIPIENTS("message.beyondlimits.preview_no_players");

        private final String translationKey;

        StartResult(String translationKey) {
            this.translationKey = translationKey;
        }

        public String translationKey() {
            return translationKey;
        }

        public boolean started() {
            return this == STARTED;
        }
    }
}
