package dev.beyondlimits.structure;

import net.minecraft.world.level.block.Block;

import java.util.Objects;

/**
 * A component count range together with the structure positions where the
 * component may replace normal casing or interior air.
 */
public record StructureComponentRule(
        Block block,
        int minimumCount,
        int maximumCount,
        Placement placement
) {
    public StructureComponentRule(Block block, int minimumCount, Placement placement) {
        this(block, minimumCount, Integer.MAX_VALUE, placement);
    }

    public StructureComponentRule {
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(placement, "placement");
        if (minimumCount < 1) {
            throw new IllegalArgumentException("minimumCount must be positive");
        }
        if (maximumCount < minimumCount) {
            throw new IllegalArgumentException("maximumCount must be >= minimumCount");
        }
    }

    public boolean allows(boolean casingPosition) {
        return switch (placement) {
            case ANY -> true;
            case CASING -> casingPosition;
            case INTERIOR -> !casingPosition;
        };
    }

    public boolean countIsValid(int count) {
        return count >= minimumCount && count <= maximumCount;
    }

    public enum Placement {
        /** Component may occupy any position inside the scanned cuboid. */
        ANY,
        /** Component may replace a position where the selected profile requires casing. */
        CASING,
        /** Component may replace a position normally required to be air. */
        INTERIOR
    }
}
