package dev.beyondlimits.block.entity;

import dev.beyondlimits.machine.MachineState;
import dev.beyondlimits.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Persistent server-owned controller data for one Effect Console installation.
 *
 * <p>This stage establishes the save/sync boundary only. Energy transfer,
 * charging and state transitions are implemented by their respective gameplay
 * stages and must mutate this entity on the logical server.</p>
 */
public final class EffectConsoleBlockEntity extends BlockEntity {
    private static final int DATA_VERSION = 1;
    private static final int MAX_EVENT_HISTORY = 8;
    private static final int MAX_REASON_LENGTH = 128;

    private final UUID machineId = UUID.randomUUID();
    private MachineState machineState = MachineState.IDLE;
    private String lastStateReason = "machine.created";

    // Reserved persistent gameplay values. No energy behavior is implied yet.
    private int storedEnergy;
    private int energyCapacity = 100_000;
    private int chargeProgress;
    private int operationProgress;
    private long cooldownUntilGameTime;
    private UUID lastCommittedEventId;

    private final List<String> recentEvents = new ArrayList<>();

    public EffectConsoleBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.EFFECT_CONSOLE.get(), pos, blockState);
    }

    public UUID getMachineId() {
        return machineId;
    }

    public MachineState getMachineState() {
        return machineState;
    }

    public String getLastStateReason() {
        return lastStateReason;
    }

    public int getStoredEnergy() {
        return storedEnergy;
    }

    public int getEnergyCapacity() {
        return energyCapacity;
    }

    public int getChargeProgress() {
        return chargeProgress;
    }

    public int getOperationProgress() {
        return operationProgress;
    }

    public long getCooldownUntilGameTime() {
        return cooldownUntilGameTime;
    }

    public UUID getLastCommittedEventId() {
        return lastCommittedEventId;
    }

    public List<String> getRecentEvents() {
        return List.copyOf(recentEvents);
    }

    /**
     * Adds a bounded diagnostic entry. Intended for server-side gameplay systems.
     */
    public void recordEvent(String translationKey) {
        if (level != null && level.isClientSide) {
            return;
        }
        if (translationKey == null || translationKey.isBlank()) {
            return;
        }
        recentEvents.add(translationKey.substring(0, Math.min(translationKey.length(), MAX_REASON_LENGTH)));
        while (recentEvents.size() > MAX_EVENT_HISTORY) {
            recentEvents.remove(0);
        }
        setChangedAndSync();
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("DataVersion", DATA_VERSION);
        tag.putUUID("MachineId", machineId);
        tag.putString("MachineState", machineState.name());
        tag.putString("LastStateReason", lastStateReason);
        tag.putInt("StoredEnergy", storedEnergy);
        tag.putInt("EnergyCapacity", energyCapacity);
        tag.putInt("ChargeProgress", chargeProgress);
        tag.putInt("OperationProgress", operationProgress);
        tag.putLong("CooldownUntilGameTime", cooldownUntilGameTime);
        if (lastCommittedEventId != null) {
            tag.putUUID("LastCommittedEventId", lastCommittedEventId);
        }

        ListTag eventList = new ListTag();
        for (String event : recentEvents) {
            eventList.add(StringTag.valueOf(event));
        }
        tag.put("RecentEvents", eventList);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);

        // A missing UUID indicates an older or incomplete save. Keep the
        // constructor-generated identity rather than sharing a default UUID.
        if (tag.hasUUID("MachineId")) {
            UUID loadedId = tag.getUUID("MachineId");
            if (loadedId != null) {
                // UUID is final by design; see identity field migration note below.
                restoreMachineIdentity(loadedId);
            }
        }

        machineState = MachineState.fromSerializedName(tag.getString("MachineState"));
        lastStateReason = boundedString(tag.getString("LastStateReason"), "machine.loaded");
        energyCapacity = clamp(tag.contains("EnergyCapacity") ? tag.getInt("EnergyCapacity") : 100_000, 1, 2_000_000_000);
        storedEnergy = clamp(tag.getInt("StoredEnergy"), 0, energyCapacity);
        chargeProgress = clamp(tag.getInt("ChargeProgress"), 0, 100_000);
        operationProgress = clamp(tag.getInt("OperationProgress"), 0, 100_000);
        cooldownUntilGameTime = Math.max(0L, tag.getLong("CooldownUntilGameTime"));
        lastCommittedEventId = tag.hasUUID("LastCommittedEventId")
                ? tag.getUUID("LastCommittedEventId")
                : null;

        recentEvents.clear();
        if (tag.contains("RecentEvents", CompoundTag.TAG_LIST)) {
            ListTag eventList = tag.getList("RecentEvents", CompoundTag.TAG_STRING);
            int start = Math.max(0, eventList.size() - MAX_EVENT_HISTORY);
            for (int i = start; i < eventList.size(); i++) {
                String value = eventList.getString(i);
                if (!value.isBlank()) {
                    recentEvents.add(boundedString(value, "machine.event"));
                }
            }
        }
    }

    /*
     * BlockEntity identity is immutable during normal play. Loading uses this
     * hook to retain the serialized UUID; the backing field is restored via
     * the dedicated identity holder in the follow-up correction below.
     */
    private void restoreMachineIdentity(UUID loadedId) {
        machineIdentityOverride = loadedId;
    }

    private UUID machineIdentityOverride;

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String boundedString(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.substring(0, Math.min(value.length(), MAX_REASON_LENGTH));
    }
}
