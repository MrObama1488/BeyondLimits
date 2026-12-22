package dev.beyondlimits.structure;

import net.minecraft.world.level.block.Block;

import java.util.Objects;

/**
 * A component count range together with an allowed placement in a machine layout.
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

    /** Legacy placement check retained for existing callers. */
    public boolean allows(boolean casingPosition) {
        return switch (placement) {
            case ANY -> true;
            case CASING, CORNERS, FLOOR -> casingPosition;
            case INTERIOR, CENTER, CEILING, INNER_WALL -> !casingPosition;
        };
    }

    public boolean allows(
            boolean casingPosition,
            int relativeX,
            int relativeY,
            int relativeZ,
            int width,
            int height,
            int depth
    ) {
        return switch (placement) {
            case ANY -> true;
            case CASING -> casingPosition;
            case INTERIOR -> !casingPosition;
            case CENTER -> !casingPosition
                    && relativeX == width / 2
                    && relativeY == height / 2
                    && relativeZ == depth / 2;
            case CORNERS -> casingPosition
                    && isOuter(relativeX, width) && isOuter(relativeY, height)
                    && isOuter(relativeZ, depth);
            case FLOOR -> casingPosition
                    && relativeY == 1
                    && isInner(relativeX, width)
                    && isInner(relativeZ, depth);
            case CEILING -> !casingPosition
                    && relativeY == height - 2
                    && isInner(relativeX, width)
                    && isInner(relativeZ, depth);
            case INNER_WALL -> !casingPosition
                    && (relativeX == 1 || relativeX == width - 2
                    || relativeZ == 1 || relativeZ == depth - 2)
                    && relativeY > 1 && relativeY < height - 2;
        };
    }

    public boolean countIsValid(int count) {
        return count >= minimumCount && count <= maximumCount;
    }

    private static boolean isOuter(int relative, int size) {
        return relative == 0 || relative == size - 1;
    }

    private static boolean isInner(int relative, int size) {
        return relative > 0 && relative < size - 1;
    }

    public enum Placement {
        /** Component may occupy any position inside the scanned cuboid. */
        ANY,
        /** Component may replace a position where the selected profile requires casing. */
        CASING,
        /** Component may replace a position normally required to be air. */
        INTERIOR,
        /** One designated central interior coordinate. */
        CENTER,
        /** One of the eight outer shell corners. */
        CORNERS,
        /** An inner raised-floor casing coordinate. */
        FLOOR,
        /** An interior cell immediately inside a side wall, excluding floor and ceiling. */
        INNER_WALL,
        /** An interior cell immediately below the roof. */
        CEILING
    }
}
