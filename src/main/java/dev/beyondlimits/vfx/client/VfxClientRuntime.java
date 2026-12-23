package dev.beyondlimits.vfx.client;

import dev.beyondlimits.vfx.config.VfxQuality;
import dev.beyondlimits.vfx.core.VfxSceneDefinition;
import dev.beyondlimits.vfx.core.VfxSceneRegistry;
import dev.beyondlimits.vfx.network.VfxSceneStartPayload;

import java.util.List;
import java.util.Optional;

/** Client-owned VFX runtime. Scene definitions are installed by client setup/migration code. */
public final class VfxClientRuntime {
    private static final VfxSceneRegistry REGISTRY = new VfxSceneRegistry();
    private static final VfxClientSceneRunner RUNNER =
            new VfxClientSceneRunner(REGISTRY, 8, VfxQuality.HIGH);

    private VfxClientRuntime() {}

    public static void registerScene(VfxSceneDefinition definition) {
        REGISTRY.register(definition);
    }

    public static void freezeRegistry() {
        REGISTRY.freeze();
    }

    public static Optional<Long> accept(VfxSceneStartPayload payload, String currentDimensionId,
                                                 long clientGameTime) {
        if (payload == null) return Optional.empty();
        return RUNNER.accept(payload.toEvent(), currentDimensionId, clientGameTime);
    }

    /** Called from a client tick/render adapter; returns phase frames for the renderer. */
    public static List<VfxClientSceneRunner.SceneFrame> collectFrames(long clientGameTime) {
        return RUNNER.collectFrames(clientGameTime);
    }

    public static void setQuality(VfxQuality quality) {
        RUNNER.setQuality(quality);
    }

    public static VfxQuality quality() {
        return RUNNER.quality();
    }

    /** Clears transient scene state without rebuilding the immutable scene registry. */
    public static void reset() {
        RUNNER.reset();
    }
}
