package dev.beyondlimits.vfx.core;

/** One named time interval in a VFX scene timeline. */
public record VfxPhase(String id, int startTick, int durationTicks) {
    public VfxPhase {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Phase id must not be blank");
        if (startTick < 0) throw new IllegalArgumentException("Phase start tick must not be negative");
        if (durationTicks <= 0) throw new IllegalArgumentException("Phase duration must be positive");
        Math.addExact(startTick, durationTicks); // Reject intervals that cannot be represented safely.
    }

    public int endTickExclusive() { return startTick + durationTicks; }

    public boolean contains(int sceneTick) {
        return sceneTick >= startTick && sceneTick < endTickExclusive();
    }

    /** Normalized progress in [0, 1), or -1 when inactive. */
    public float progressAt(int sceneTick) {
        return contains(sceneTick) ? (sceneTick - startTick) / (float) durationTicks : -1.0F;
    }
}
