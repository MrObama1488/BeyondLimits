package dev.beyondlimits.structure;

import dev.beyondlimits.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Validates a hollow cuboid made from reinforced casing.
 *
 * The supplied positions are opposite corners of the structure bounds.
 * Every block on the six outer faces must be reinforced casing; every
 * block strictly inside the shell must be air.
 *
 * The validator never requests an unloaded chunk. This is important on a
 * dedicated server: a scan must not synchronously load terrain just because
 * a player points the surveyor at a structure crossing a chunk boundary.
 */
public final class StructureValidator {
    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 16;

    private StructureValidator() {
    }

    public static StructureScanResult scan(Level level, BlockPos firstCorner, BlockPos secondCorner) {
        int minX = Math.min(firstCorner.getX(), secondCorner.getX());
        int minY = Math.min(firstCorner.getY(), secondCorner.getY());
        int minZ = Math.min(firstCorner.getZ(), secondCorner.getZ());
        int maxX = Math.max(firstCorner.getX(), secondCorner.getX());
        int maxY = Math.max(firstCorner.getY(), secondCorner.getY());
        int maxZ = Math.max(firstCorner.getZ(), secondCorner.getZ());

        int width = maxX - minX + 1;
        int height = maxY - minY + 1;
        int depth = maxZ - minZ + 1;

        if (width < MIN_SIZE || height < MIN_SIZE || depth < MIN_SIZE) {
            return StructureScanResult.failure("too_small", width, height, depth);
        }
        if (width > MAX_SIZE || height > MAX_SIZE || depth > MAX_SIZE) {
            return StructureScanResult.failure("too_large", width, height, depth);
        }

        if (minY < level.getMinBuildHeight()) {
            return StructureScanResult.failure(
                    "outside_world", width, height, depth,
                    new BlockPos(minX, minY, minZ)
            );
        }
        if (maxY >= level.getMaxBuildHeight()) {
            return StructureScanResult.failure(
                    "outside_world", width, height, depth,
                    new BlockPos(minX, maxY, minZ)
            );
        }

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);

                    if (!level.hasChunkAt(cursor)) {
                        return StructureScanResult.failure(
                                "unloaded_chunk", width, height, depth, cursor
                        );
                    }

                    boolean shell = x == minX || x == maxX
                            || y == minY || y == maxY
                            || z == minZ || z == maxZ;
                    BlockState state = level.getBlockState(cursor);

                    if (shell && !state.is(ModBlocks.REINFORCED_CASING.get())) {
                        return StructureScanResult.failure(
                                "missing_casing", width, height, depth, cursor
                        );
                    }
                    if (!shell && !state.isAir()) {
                        return StructureScanResult.failure(
                                "interior_not_empty", width, height, depth, cursor
                        );
                    }
                }
            }
        }

        return StructureScanResult.success(width, height, depth);
    }
}
