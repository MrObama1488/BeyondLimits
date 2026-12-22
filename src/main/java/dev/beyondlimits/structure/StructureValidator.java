package dev.beyondlimits.structure;

import dev.beyondlimits.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Validates bounded axis-aligned casing structures without loading terrain.
 * The legacy scan entry points retain their original hollow-cuboid behavior.
 */
public final class StructureValidator {
    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 16;

    private StructureValidator() {
    }

    public static StructureScanResult scan(Level level, BlockPos firstCorner, BlockPos secondCorner) {
        return scan(level, firstCorner, secondCorner, GeometryProfile.HOLLOW_CUBOID);
    }

    public static StructureScanResult scan(
            Level level, BlockPos firstCorner, BlockPos secondCorner, GeometryProfile profile
    ) {
        return scan(level, firstCorner, secondCorner, profile, StructureRequirements.none());
    }

    public static StructureScanResult scan(
            Level level, BlockPos firstCorner, BlockPos secondCorner,
            GeometryProfile profile, StructureRequirements requirements
    ) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(firstCorner, "firstCorner");
        Objects.requireNonNull(secondCorner, "secondCorner");
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(requirements, "requirements");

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
            return StructureScanResult.failure("outside_world", width, height, depth,
                    new BlockPos(minX, minY, minZ));
        }
        if (maxY >= level.getMaxBuildHeight()) {
            return StructureScanResult.failure("outside_world", width, height, depth,
                    new BlockPos(minX, maxY, minZ));
        }

        Map<Block, Integer> foundComponents = new HashMap<>();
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

                    boolean boundary = x == minX || x == maxX
                            || y == minY || y == maxY
                            || z == minZ || z == maxZ;
                    boolean casingRequired = profile.requiresCasing(
                            boundary, x - minX, y - minY, z - minZ, width, height, depth
                    );

                    BlockState state = level.getBlockState(cursor);
                    StructureComponentRule matchedRule = null;
                    for (StructureComponentRule rule : requirements.rules().values()) {
                        if (state.is(rule.block())) {
                            matchedRule = rule;
                            break;
                        }
                    }

                    if (matchedRule != null) {
                        if (!matchedRule.allows(
                                casingRequired, x - minX, y - minY, z - minZ, width, height, depth
                        )) {
                            String issue = "misplaced:" + BuiltInRegistries.BLOCK.getKey(matchedRule.block());
                            return StructureScanResult.failure(
                                    "misplaced_component", width, height, depth, cursor,
                                    java.util.List.of(issue)
                            );
                        }
                        int found = foundComponents.merge(matchedRule.block(), 1, Integer::sum);
                        if (found > matchedRule.maximumCount()) {
                            String issue = "too_many:" + BuiltInRegistries.BLOCK.getKey(matchedRule.block())
                                    + "|found=" + found + "|maximum=" + matchedRule.maximumCount();
                            return StructureScanResult.failure(
                                    "too_many_components", width, height, depth, cursor,
                                    java.util.List.of(issue)
                            );
                        }
                        continue;
                    }

                    if (casingRequired && !state.is(ModBlocks.REINFORCED_CASING.get())) {
                        if (!requirements.rules().isEmpty() && !state.isAir()) {
                            String issue = "unexpected:" + BuiltInRegistries.BLOCK.getKey(state.getBlock());
                            return StructureScanResult.failure(
                                    "incompatible_component", width, height, depth, cursor,
                                    java.util.List.of(issue)
                            );
                        }
                        return StructureScanResult.failure(
                                "missing_casing", width, height, depth, cursor
                        );
                    }
                    if (!casingRequired && !state.isAir()) {
                        if (!requirements.rules().isEmpty()) {
                            String issue = "unexpected:" + BuiltInRegistries.BLOCK.getKey(state.getBlock());
                            return StructureScanResult.failure(
                                    "incompatible_component", width, height, depth, cursor,
                                    java.util.List.of(issue)
                            );
                        }
                        return StructureScanResult.failure(
                                "interior_not_empty", width, height, depth, cursor
                        );
                    }
                }
            }
        }

        if (!requirements.isSatisfiedBy(foundComponents)) {
            String reason = requirements.hasExceededMaximum(foundComponents)
                    ? "too_many_components"
                    : "missing_component";
            return StructureScanResult.failure(
                    reason, width, height, depth, null,
                    requirements.describeIssues(foundComponents)
            );
        }

        int interiorVolume = profile.interiorVolume(width, height, depth);
        return StructureScanResult.success(
                width, height, depth, interiorVolume,
                requirements.componentCountsById(foundComponents)
        );
    }
}
