package dev.beyondlimits.vfx.core;

/** Immutable, data-only description of a reusable visual scene. */
public record VfxSceneDefinition(String id, VfxTimeline timeline) {
    public VfxSceneDefinition {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Scene id must not be blank");
        if (timeline == null) throw new IllegalArgumentException("Scene timeline must not be null");
    }
}
