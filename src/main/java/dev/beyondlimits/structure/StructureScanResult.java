package dev.beyondlimits.structure;

/**
 * Immutable result of a reinforced-casing structure scan.
 */
public record StructureScanResult(
        boolean valid,
        String reason,
        int width,
        int height,
        int depth,
        int interiorVolume
) {
    public static StructureScanResult success(int width, int height, int depth) {
        int volume = Math.max(0, width - 2) * Math.max(0, height - 2) * Math.max(0, depth - 2);
        return new StructureScanResult(true, "valid", width, height, depth, volume);
    }

    public static StructureScanResult failure(String reason, int width, int height, int depth) {
        return new StructureScanResult(false, reason, width, height, depth, 0);
    }
}
