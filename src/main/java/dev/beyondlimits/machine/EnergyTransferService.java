package dev.beyondlimits.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Bounded, adjacent-node energy transfer. It never loads chunks and only
 * transfers from explicitly output-enabled nodes to input-enabled nodes.
 */
public final class EnergyTransferService {
    private static final Map<ServerLevel, Map<Long, Long>> LAST_TRANSFER_TICK = new WeakHashMap<>();

    private EnergyTransferService() {
    }

    public static int transferFrom(ServerLevel level, BlockPos sourcePos) {
        if (level == null || sourcePos == null || !level.getServer().isSameThread()
                || !level.hasChunkAt(sourcePos)) return 0;
        BlockEntity sourceEntity = level.getBlockEntity(sourcePos);
        if (!(sourceEntity instanceof MachineEnergyNode source)
                || !source.canExtractMachineEnergy()
                || !claimSourceTick(level, sourcePos.asLong())) return 0;

        int movedTotal = 0;
        for (Direction direction : Direction.values()) {
            if (movedTotal >= source.getEnergyBuffer().getMaxExtract()) break;
            BlockPos targetPos = sourcePos.relative(direction);
            if (!level.hasChunkAt(targetPos)) continue;

            BlockEntity targetEntity = level.getBlockEntity(targetPos);
            if (!(targetEntity instanceof MachineEnergyNode target)
                    || !target.canReceiveMachineEnergy()) continue;

            int edgeBudget = Math.min(
                    MachineEnergyConfig.NETWORK_TRANSFER_PER_EDGE_PER_TICK,
                    source.getEnergyBuffer().getMaxExtract() - movedTotal
            );
            int simulatedExtract = source.extractMachineEnergy(edgeBudget, true);
            int simulatedReceive = target.receiveMachineEnergy(simulatedExtract, true);
            int planned = Math.min(simulatedExtract, simulatedReceive);
            if (planned <= 0) continue;

            int extracted = source.extractMachineEnergy(planned, false);
            int accepted = target.receiveMachineEnergy(extracted, false);
            if (accepted < extracted) {
                // In the single-threaded server tick this should only occur if
                // another mutation intervened. Return the unaccepted remainder.
                source.getEnergyBuffer().refund(extracted - accepted);
            }
            movedTotal += accepted;
            sourceEntity.setChanged();
            targetEntity.setChanged();
        }
        return movedTotal;
    }

    /**
     * Enforces the source's configured extraction budget as a once-per-game-tick
     * allowance, even if a future caller accidentally invokes this service twice.
     */
    private static synchronized boolean claimSourceTick(ServerLevel level, long packedPos) {
        long gameTime = level.getGameTime();
        Map<Long, Long> bySource = LAST_TRANSFER_TICK.computeIfAbsent(level, ignored -> new HashMap<>());
        bySource.entrySet().removeIf(entry -> entry.getValue() != gameTime);
        if (bySource.containsKey(packedPos)) {
            return false;
        }
        bySource.put(packedPos, gameTime);
        return true;
    }
}
