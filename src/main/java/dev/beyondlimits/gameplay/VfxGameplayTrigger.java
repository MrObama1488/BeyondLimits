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

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Gameplay adapter between authoritative machine state and the shared VFX runtime.
 * It validates a saved machine structure and rate-limits requests before dispatch.
 * Rendering, scene simulation and client quality selection remain VFX-owned.
 */
public final class VfxGameplayTrigger {
    private static final double AUDIENCE_RADIUS = 56.0D;
    private static final double AUDIENCE_RADIUS_SQUARED =
            AUDIENCE_RADIUS * AUDIENCE_RADIUS;
    private static final long CONSOLE_COOLDOWN_TICKS = 40L;

    /*
     * Runtime-only request throttling. Weak server-level keys prevent stale server
     * instances being retained across integrated-server shutdown/restart.
     */
    private static final Map<ServerLevel, Map<Long, Long>> LAST_START_BY_LEVEL =
            new WeakHashMap<>();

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
        if (profile < 0 || profile > 2) {
            return StartResult.INVALID_PROFILE;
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

        StructureScanResult validation = StructureValidator.scan(
                level, savedScan.minPos(), savedScan.maxPos(), geometry, requirements
        );
        if (!validation.valid()) {
            return "unloaded_chunk".equals(validation.reason())
                    ? StartResult.UNLOADED_STRUCTURE_CHUNK
                    : StartResult.STRUCTURE_INVALID;
        }

        double originX = consolePos.getX() + 0.5D;
        double originY = consolePos.getY() + 1.0D;
        double originZ = consolePos.getZ() + 0.5D;
        int recipients = 0;
        for (ServerPlayer candidate : level.players()) {
            if (candidate.distanceToSqr(originX, originY, originZ)
                    <= AUDIENCE_RADIUS_SQUARED) {
                recipients++;
            }
        }
        if (recipients == 0) {
            return StartResult.NO_RECIPIENTS;
        }
        if (!claimConsoleCooldown(level, consolePos, level.getGameTime())) {
            return StartResult.COOLDOWN;
        }

        VfxSceneStartEvent event = new VfxSceneStartEvent(
                "showcase_" + profile,
                dimensionId,
                originX,
                originY,
                originZ,
                level.getRandom().nextLong(),
                level.getGameTime()
        );

        for (ServerPlayer candidate : level.players()) {
            if (candidate.distanceToSqr(originX, originY, originZ)
                    <= AUDIENCE_RADIUS_SQUARED) {
                VfxNetwork.sendToPlayer(candidate, event);
            }
        }
        return StartResult.STARTED;
    }

    /**
     * Claims one start slot per console. Calls are serialized on the server thread;
     * synchronization also protects tests or future callers outside that thread.
     */
    private static synchronized boolean claimConsoleCooldown(
            ServerLevel level, BlockPos consolePos, long gameTime
    ) {
        Map<Long, Long> starts = LAST_START_BY_LEVEL.computeIfAbsent(
                level, ignored -> new HashMap<>());
        long positionKey = consolePos.asLong();

        Iterator<Map.Entry<Long, Long>> iterator = starts.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, Long> entry = iterator.next();
            long elapsed = gameTime - entry.getValue();
            if (elapsed < 0L || elapsed >= CONSOLE_COOLDOWN_TICKS) {
                iterator.remove();
            }
        }

        Long previousStart = starts.get(positionKey);
        if (previousStart != null && gameTime - previousStart < CONSOLE_COOLDOWN_TICKS) {
            return false;
        }
        starts.put(positionKey, gameTime);
        return true;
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
        INVALID_PROFILE("message.beyondlimits.preview_invalid_profile"),
        UNKNOWN_STRUCTURE_PROFILE("message.beyondlimits.preview_unknown_profile"),
        UNLOADED_STRUCTURE_CHUNK("message.beyondlimits.preview_unloaded"),
        STRUCTURE_INVALID("message.beyondlimits.preview_invalid_structure"),
        NO_RECIPIENTS("message.beyondlimits.preview_no_players"),
        COOLDOWN("message.beyondlimits.preview_cooldown");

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
