package dev.beyondlimits.structure;

import net.minecraft.world.level.block.Block;

import java.util.Objects;

/**
 * A machine component count together with the kind of structure position
 * where that component is allowed to replace the normal casing/air block.
 */
public record StructureComponentRule(Block block, int minimumCount, Placement placement) {
    public StructureComponentRule {
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(placement, "placement");
        if (minimumCount < 1) {
            throw new IllegalArgumentException("minimumCount must be positive");
        }
    }

    public boolean allows(boolean casingPosition) {
        return switch (placement) {
            case ANY -> true;
            case CASING -> casingPosition;
            case INTERIOR -> !casingPosition;
        };
    }

    public enum Placement {
        /** Component may replace any position inside the scanned cuboid. */
        ANY,
        /** Component may replace a position where the selected profile requires casing. */
        CASING,
        /** Component may replace a position normally required to be air. */
        INTERIOR
    }
}
