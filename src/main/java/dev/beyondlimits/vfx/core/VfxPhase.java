package dev.beyondlimits.vfx.core;

/** One named time interval in a VFX scene timeline. */
public record VfxPhase(String id, int startTick, int durationTicks) {
    public VfxPhase {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Phase id must not be blank");
        if (startTick < 0) throw new IllegalArgumentException("Phase start tick must not be negative");
        if (durationTicks <= 0) throw new IllegalArgumentException("Phase duration must be positive");
        Math.addExact(startTick, durationTicks);
    }

    public int endTickExclusive() {
        return startTick + durationTicks;
    }

    public boolean contains(int sceneTick) {
        return sceneTick >= startTick && sceneTick < endTickExclusive();
    }

    public boolean contains(float sceneTick) {
        return Float.isFinite(sceneTick)
                && sceneTick >= startTick
                && sceneTick < endTickExclusive();
    }

    /** Normalized progress in [0, 1), or -1 when inactive. */
    public float progressAt(int sceneTick) {
        return progressAt((float) sceneTick);
    }

    /** Fractional progress for smooth rendering between simulation ticks. */
    public float progressAt(float sceneTick) {
        return contains(sceneTick) ? (sceneTick - startTick) / durationTicks : -1.0F;
    }
}
