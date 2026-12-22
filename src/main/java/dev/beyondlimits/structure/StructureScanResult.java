package dev.beyondlimits.structure;

import net.minecraft.core.BlockPos;

/**
 * Immutable result of a structure scan.
 *
 * problemPos is null for successful scans and for failures that are not tied
 * to one specific block (for example, invalid overall dimensions).
 */
public record StructureScanResult(
        boolean valid,
        String reason,
        int width,
        int height,
        int depth,
        int interiorVolume,
        BlockPos problemPos
) {
    public StructureScanResult(
            boolean valid,
            String reason,
            int width,
            int height,
            int depth,
            int interiorVolume
    ) {
        this(valid, reason, width, height, depth, interiorVolume, null);
    }

    public static StructureScanResult success(int width, int height, int depth) {
        int hollowInterior = Math.max(0, width - 2)
                * Math.max(0, height - 2)
                * Math.max(0, depth - 2);
        return success(width, height, depth, hollowInterior);
    }

    public static StructureScanResult success(
            int width,
            int height,
            int depth,
            int interiorVolume
    ) {
        return new StructureScanResult(
                true, "valid", width, height, depth, Math.max(0, interiorVolume), null
        );
    }

    public static StructureScanResult failure(String reason, int width, int height, int depth) {
        return failure(reason, width, height, depth, null);
    }

    public static StructureScanResult failure(
            String reason,
            int width,
            int height,
            int depth,
            BlockPos problemPos
    ) {
        return new StructureScanResult(false, reason, width, height, depth, 0,
                problemPos == null ? null : problemPos.immutable());
    }

    /** Number of casing blocks required by the selected structure profile. */
    public int shellBlocks() {
        return Math.max(0, outerVolume() - interiorVolume);
    }

    public int outerVolume() {
        return width * height * depth;
    }
}
