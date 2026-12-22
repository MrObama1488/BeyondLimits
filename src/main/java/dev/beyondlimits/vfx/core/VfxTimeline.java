package dev.beyondlimits.vfx.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Immutable timeline supporting overlapping visual phases. */
public final class VfxTimeline {
    private final List<VfxPhase> phases;
    private final int durationTicks;

    public VfxTimeline(List<VfxPhase> phases) {
        if (phases == null || phases.isEmpty()) {
            throw new IllegalArgumentException("A VFX timeline needs at least one phase");
        }
        List<VfxPhase> sorted = new ArrayList<>(phases);
        sorted.sort(Comparator.comparingInt(VfxPhase::startTick));
        this.phases = List.copyOf(sorted);
        this.durationTicks = sorted.stream().mapToInt(VfxPhase::endTickExclusive).max().orElseThrow();
    }

    public List<VfxPhase> phases() { return phases; }
    public int durationTicks() { return durationTicks; }
    public boolean isComplete(int sceneTick) { return sceneTick >= durationTicks; }

    /** Returns all active phases at an exact simulation tick. */
    public List<ActivePhase> activeAt(int sceneTick) {
        return activeAt((float) sceneTick);
    }

    /** Returns all active phases at a fractional render time; overlap is intentional. */
    public List<ActivePhase> activeAt(float sceneTick) {
        if (!Float.isFinite(sceneTick) || sceneTick < 0.0F || sceneTick >= durationTicks) {
            return List.of();
        }
        List<ActivePhase> active = new ArrayList<>();
        for (VfxPhase phase : phases) {
            float progress = phase.progressAt(sceneTick);
            if (progress >= 0.0F) active.add(new ActivePhase(phase, progress));
        }
        return List.copyOf(active);
    }

    public record ActivePhase(VfxPhase phase, float progress) {}
}
