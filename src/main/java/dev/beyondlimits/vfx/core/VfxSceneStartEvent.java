package dev.beyondlimits.vfx.core;

/**
 * Transport-neutral description of a scene start.
 *
 * This is a protocol contract only; NeoForge payload registration/serialization belongs
 * in a dedicated networking adapter and must be wired after its exact 1.21.1 API is verified.
 */
public record VfxSceneStartEvent(
        String sceneId,
        String dimensionId,
        double x,
        double y,
        double z,
        long seed,
        long startGameTime) {

    public VfxSceneStartEvent {
        if (sceneId == null || sceneId.isBlank()) {
            throw new IllegalArgumentException("Scene id must not be blank");
        }
        if (dimensionId == null || dimensionId.isBlank()) {
            throw new IllegalArgumentException("Dimension id must not be blank");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Scene origin must contain finite coordinates");
        }
        if (startGameTime < 0L) {
            throw new IllegalArgumentException("Start game time must not be negative");
        }
    }
}
