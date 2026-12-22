package dev.beyondlimits.structure;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Map;

/** Immutable, bounded result of a structure scan and its component diagnostics. */
public record StructureScanResult(
        boolean valid,
        String reason,
        int width,
        int height,
        int depth,
        int interiorVolume,
        BlockPos problemPos,
        List<String> componentIssues,
        Map<String, Integer> componentCounts
) {
    public StructureScanResult {
        problemPos = problemPos == null ? null : problemPos.immutable();
        componentIssues = componentIssues == null ? List.of() : List.copyOf(componentIssues);
        componentCounts = componentCounts == null ? Map.of() : Map.copyOf(componentCounts);
    }

    /** Backwards-compatible constructor for the previous seven-field result. */
    public StructureScanResult(
            boolean valid, String reason, int width, int height, int depth,
            int interiorVolume, BlockPos problemPos
    ) {
        this(valid, reason, width, height, depth, interiorVolume, problemPos, List.of(), Map.of());
    }

    /** Backwards-compatible constructor for the original six-field result. */
    public StructureScanResult(
            boolean valid, String reason, int width, int height, int depth, int interiorVolume
    ) {
        this(valid, reason, width, height, depth, interiorVolume, null, List.of(), Map.of());
    }

    public static StructureScanResult success(int width, int height, int depth) {
        int hollowInterior = Math.max(0, width - 2)
                * Math.max(0, height - 2)
                * Math.max(0, depth - 2);
        return success(width, height, depth, hollowInterior);
    }

    public static StructureScanResult success(
            int width, int height, int depth, int interiorVolume
    ) {
        return success(width, height, depth, interiorVolume, Map.of());
    }

    public static StructureScanResult success(
            int width, int height, int depth, int interiorVolume,
            Map<String, Integer> componentCounts
    ) {
        return new StructureScanResult(
                true, "valid", width, height, depth, Math.max(0, interiorVolume),
                null, List.of(), componentCounts
        );
    }

    public static StructureScanResult failure(String reason, int width, int height, int depth) {
        return failure(reason, width, height, depth, null);
    }

    public static StructureScanResult failure(
            String reason, int width, int height, int depth, BlockPos problemPos
    ) {
        return failure(reason, width, height, depth, problemPos, List.of());
    }

    public static StructureScanResult failure(
            String reason, int width, int height, int depth,
            BlockPos problemPos, List<String> componentIssues
    ) {
        return new StructureScanResult(
                false, reason, width, height, depth, 0,
                problemPos, componentIssues, Map.of()
        );
    }

    /** Number of casing blocks required by the selected structure profile. */
    public int shellBlocks() {
        return Math.max(0, outerVolume() - interiorVolume);
    }

    public int outerVolume() {
        return width * height * depth;
    }
}
