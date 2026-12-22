package dev.beyondlimits.structure;

import net.minecraft.core.BlockPos;

/**
 * Immutable result of a reinforced-casing structure scan.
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
    /**
     * Retains the original constructor shape for callers compiled against the
     * previous result model.
     */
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
        int volume = Math.max(0, width - 2) * Math.max(0, height - 2) * Math.max(0, depth - 2);
        return new StructureScanResult(true, "valid", width, height, depth, volume, null);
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

    /**
     * Number of casing blocks required by the six faces of this hollow cuboid.
     */
    public int shellBlocks() {
        int outerVolume = width * height * depth;
        return Math.max(0, outerVolume - interiorVolume);
    }

    public int outerVolume() {
        return width * height * depth;
    }
}
