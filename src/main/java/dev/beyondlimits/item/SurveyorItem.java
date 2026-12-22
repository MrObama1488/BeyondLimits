package dev.beyondlimits.item;

import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.structure.SavedStructureData;
import dev.beyondlimits.structure.GeometryProfile;
import dev.beyondlimits.structure.StructureRequirements;
import dev.beyondlimits.structure.StructureScanResult;
import dev.beyondlimits.structure.StructureValidator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Scans a connected reinforced-casing shell when used on one of its blocks.
 */
public final class SurveyorItem extends Item {
    private static final int SEARCH_RADIUS = StructureValidator.MAX_SIZE;
    private static final int MAX_VISITED = 4096;

    public SurveyorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        BlockPos origin = context.getClickedPos();
        if (!level.getBlockState(origin).is(ModBlocks.REINFORCED_CASING.get())) {
            return InteractionResult.PASS;
        }

        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(origin);
        visited.add(origin);

        int minX = origin.getX();
        int minY = origin.getY();
        int minZ = origin.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;

        while (!queue.isEmpty() && visited.size() <= MAX_VISITED) {
            BlockPos current = queue.removeFirst();
            minX = Math.min(minX, current.getX());
            minY = Math.min(minY, current.getY());
            minZ = Math.min(minZ, current.getZ());
            maxX = Math.max(maxX, current.getX());
            maxY = Math.max(maxY, current.getY());
            maxZ = Math.max(maxZ, current.getZ());

            for (Direction direction : Direction.values()) {
                BlockPos next = current.relative(direction);
                if (Math.abs(next.getX() - origin.getX()) > SEARCH_RADIUS
                        || Math.abs(next.getY() - origin.getY()) > SEARCH_RADIUS
                        || Math.abs(next.getZ() - origin.getZ()) > SEARCH_RADIUS
                        || visited.contains(next)) {
                    continue;
                }

                // There cannot be connected casing outside the world's build height.
                // Ignore those neighbours rather than misreporting them as unloaded chunks.
                if (next.getY() < level.getMinBuildHeight()
                        || next.getY() >= level.getMaxBuildHeight()) {
                    continue;
                }

                // Do not call getBlockState until the chunk is known to be loaded.
                // Otherwise a scan can unexpectedly trigger synchronous chunk loads.
                if (!level.hasChunkAt(next)) {
                    sendFailure(player, "unloaded_chunk", next);
                    return InteractionResult.CONSUME;
                }

                if (level.getBlockState(next).is(ModBlocks.REINFORCED_CASING.get())) {
                    visited.add(next);
                    queue.addLast(next);
                }
            }
        }

        if (visited.size() > MAX_VISITED) {
            player.sendSystemMessage(Component.translatable("structure.beyondlimits.search_limit"));
            return InteractionResult.CONSUME;
        }

        // Sneaking selects the machine layout; ordinary use preserves the legacy
        // hollow-shell scan so existing player-built structures remain compatible.
        boolean machineMode = player.isShiftKeyDown();
        GeometryProfile profile = machineMode
                ? GeometryProfile.RAISED_FLOOR_CUBOID
                : GeometryProfile.HOLLOW_CUBOID;
        StructureRequirements requirements = machineMode
                ? StructureRequirements.inInterior(ModBlocks.EFFECT_CONSOLE.get(), 1)
                : StructureRequirements.none();
        if (machineMode) {
            player.sendSystemMessage(Component.translatable("structure.beyondlimits.machine_scan_hint"));
        }

        StructureScanResult result = StructureValidator.scan(
                level,
                new BlockPos(minX, minY, minZ),
                new BlockPos(maxX, maxY, maxZ),
                profile,
                requirements
        );

        if (result.valid()) {
            if (level instanceof ServerLevel serverLevel) {
                SavedStructureData.get(serverLevel).saveScan(
                        serverLevel,
                        new BlockPos(minX, minY, minZ),
                        new BlockPos(maxX, maxY, maxZ),
                        result,
                        profile
                );
            }
            player.sendSystemMessage(Component.translatable(
                    "structure.beyondlimits.report",
                    result.width(),
                    result.height(),
                    result.depth(),
                    result.interiorVolume(),
                    result.shellBlocks()
            ));
            player.sendSystemMessage(Component.translatable("structure.beyondlimits.saved"));
        } else {
            sendFailure(player, result.reason(), result.problemPos());
        }
        return InteractionResult.CONSUME;
    }

    private static void sendFailure(Player player, String reason, BlockPos problemPos) {
        player.sendSystemMessage(Component.translatable("structure.beyondlimits." + reason));
        if (problemPos != null) {
            player.sendSystemMessage(Component.translatable(
                    "structure.beyondlimits.problem_position",
                    problemPos.getX(),
                    problemPos.getY(),
                    problemPos.getZ()
            ));
        }
    }
}
