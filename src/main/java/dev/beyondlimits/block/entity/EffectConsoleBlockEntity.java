package dev.beyondlimits.block.entity;

import dev.beyondlimits.machine.MachineState;
import dev.beyondlimits.machine.MachineEnergyBuffer;
import dev.beyondlimits.machine.MachineEnergyConfig;
import dev.beyondlimits.machine.MachineEnergyNode;
import dev.beyondlimits.registry.ModBlockEntities;
import dev.beyondlimits.structure.GeometryProfile;
import dev.beyondlimits.structure.StructureValidator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent server-owned controller data for one Effect Console installation.
 *
 * <p>This stage establishes the save/sync boundary only. Energy transfer,
 * charging and state transitions are implemented by their respective gameplay
 * stages and must mutate this entity on the logical server.</p>
 */
public final class EffectConsoleBlockEntity extends BlockEntity implements MachineEnergyNode {
    private static final int DATA_VERSION = 1;
    private static final int MAX_EVENT_HISTORY = 8;
    private static final int MAX_REASON_LENGTH = 128;

    private UUID machineId = UUID.randomUUID();
    private MachineState machineState = MachineState.IDLE;
    private String lastStateReason = "machine.created";

    // The console is an input-only energy sink in this stage.
    private final MachineEnergyBuffer energyBuffer = new MachineEnergyBuffer(
            MachineEnergyConfig.CONSOLE_CAPACITY,
            MachineEnergyConfig.CONSOLE_MAX_RECEIVE_PER_TICK,
            MachineEnergyConfig.CONSOLE_MAX_EXTRACT_PER_TICK
    );
    // Runtime-only receive budget; never persisted across server ticks/restarts.
    private long energyReceiveBudgetTick = Long.MIN_VALUE;
    private int energyReceivedThisTick;
    private int chargeProgress;
    private int operationProgress;
    private long cooldownUntilGameTime;
    private UUID lastCommittedEventId;

    private final List<String> recentEvents = new ArrayList<>();

    private boolean structureValidated;
    private String structureDimension = "";
    private long structureMin;
    private long structureMax;
    private String structureProfile = GeometryProfile.HOLLOW_CUBOID.name();
    private long structureValidatedAt;
    private final Map<String, Integer> installedComponents = new LinkedHashMap<>();

    public EffectConsoleBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.EFFECT_CONSOLE.get(), pos, blockState);
    }

    /**
     * Server-authoritative controller tick. Energy sources are discovered only
     * in already-loaded adjacent positions; transfer itself remains bounded by
     * EnergyTransferService and each source's per-tick allowance.
     */
    public static void serverTick(
            Level level, BlockPos pos, BlockState state, EffectConsoleBlockEntity controller
    ) {
        if (!(level instanceof ServerLevel serverLevel) || serverLevel.isClientSide
                || !serverLevel.getServer().isSameThread()) {
            return;
        }

        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.relative(direction);
            if (!serverLevel.hasChunkAt(neighborPos)) {
                continue;
            }
            BlockEntity neighbor = serverLevel.getBlockEntity(neighborPos);
            if (neighbor instanceof MachineEnergyNode node && node.canExtractMachineEnergy()) {
                dev.beyondlimits.machine.EnergyTransferService.transferFrom(serverLevel, neighborPos);
            }
        }

        controller.updateChargeState(serverLevel.getGameTime());
    }

    private void updateChargeState(long gameTime) {
        MachineState nextState;
        int nextProgress;

        if (machineState == MachineState.ACTIVATING) {
            return;
        }
        if (machineState == MachineState.COOLDOWN && gameTime < cooldownUntilGameTime) {
            return;
        }
        if (!structureValidated) {
            nextState = MachineState.IDLE;
            nextProgress = 0;
        } else {
            int stored = energyBuffer.getStored();
            int target = MachineEnergyConfig.CONSOLE_READY_THRESHOLD;
            nextProgress = (int) Math.min(100L, (long) stored * 100L / target);
            if (stored >= target) {
                nextState = MachineState.READY;
                nextProgress = 100;
            } else if (stored > 0) {
                nextState = MachineState.CHARGING;
            } else {
                nextState = MachineState.IDLE;
            }
        }

        if (nextState == machineState && nextProgress == chargeProgress) {
            return;
        }
        machineState = nextState;
        chargeProgress = nextProgress;
        lastStateReason = switch (nextState) {
            case IDLE -> structureValidated ? "energy.empty" : "structure.not_validated";
            case CHARGING -> "energy.charging";
            case READY -> "energy.threshold_reached";
            case ASSEMBLING -> "machine.assembling";
            case ACTIVATING -> "machine.activating";
            case COOLDOWN -> "machine.cooldown";
        };
        setChangedAndSync();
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
        return energyBuffer.getStored();
    }

    public int getEnergyCapacity() {
        return energyBuffer.getCapacity();
    }

    @Override
    public MachineEnergyBuffer getEnergyBuffer() {
        return energyBuffer;
    }

    @Override
    public boolean canReceiveMachineEnergy() {
        return level != null && !level.isClientSide && machineState != MachineState.ACTIVATING;
    }

    @Override
    public boolean canExtractMachineEnergy() {
        return false;
    }

    @Override
    public int receiveMachineEnergy(int amount, boolean simulate) {
        if (level == null || level.isClientSide || !canReceiveMachineEnergy()) return 0;
        long gameTime = level.getGameTime();
        if (energyReceiveBudgetTick != gameTime) {
            energyReceiveBudgetTick = gameTime;
            energyReceivedThisTick = 0;
        }
        int remainingBudget = Math.max(
                0, MachineEnergyConfig.CONSOLE_MAX_RECEIVE_PER_TICK - energyReceivedThisTick
        );
        int accepted = energyBuffer.receive(Math.min(amount, remainingBudget), simulate);
        if (!simulate && accepted > 0) {
            energyReceivedThisTick += accepted;
            setChangedAndSync();
        }
        return accepted;
    }

    @Override
    public int extractMachineEnergy(int amount, boolean simulate) {
        // The controller never exports energy. Consumption is a separate,
        // explicit server-side operation so network transfer cannot drain it.
        return 0;
    }

    public boolean consumeMachineEnergy(int amount) {
        if (level == null || level.isClientSide || amount <= 0 || energyBuffer.getStored() < amount) {
            return false;
        }
        if (!energyBuffer.consume(amount)) {
            return false;
        }
        setChangedAndSync();
        return true;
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

    public boolean isStructureValidated() {
        return structureValidated;
    }

    public String getStructureDimension() {
        return structureDimension;
    }

    public BlockPos getStructureMinPos() {
        return structureValidated ? BlockPos.of(structureMin) : null;
    }

    public BlockPos getStructureMaxPos() {
        return structureValidated ? BlockPos.of(structureMax) : null;
    }

    public GeometryProfile getStructureProfile() {
        return structureValidated ? GeometryProfile.valueOf(structureProfile) : null;
    }

    public long getStructureValidatedAt() {
        return structureValidatedAt;
    }

    public Map<String, Integer> getInstalledComponents() {
        return Map.copyOf(installedComponents);
    }

    /**
     * Binds this controller to a validated, loaded structure. The caller must
     * have completed the bounded StructureValidator scan before invoking this.
     */
    public boolean bindValidatedStructure(
            ServerLevel serverLevel,
            BlockPos min,
            BlockPos max,
            GeometryProfile profile,
            Map<String, Integer> componentCounts
    ) {
        if (serverLevel == null || serverLevel != level || serverLevel.isClientSide
                || serverLevel.getBlockEntity(worldPosition) != this
                || min == null || max == null || profile == null || componentCounts == null
                || !isValidBounds(min, max) || !contains(min, max, worldPosition)) {
            return false;
        }

        structureDimension = serverLevel.dimension().location().toString();
        structureMin = min.asLong();
        structureMax = max.asLong();
        structureProfile = profile.name();
        structureValidatedAt = serverLevel.getGameTime();
        structureValidated = true;

        installedComponents.clear();
        for (Map.Entry<String, Integer> entry : componentCounts.entrySet()) {
            if (installedComponents.size() >= 32) {
                break;
            }
            String id = entry.getKey();
            Integer count = entry.getValue();
            if (id != null && !id.isBlank() && count != null && count > 0) {
                installedComponents.put(
                        boundedString(id, "beyondlimits:unknown_component"),
                        clamp(count, 0, 4096)
                );
            }
        }

        lastStateReason = "structure.validated";
        setChangedAndSync();
        return true;
    }

    public void clearStructureBinding(String reason) {
        if (level != null && level.isClientSide) {
            return;
        }
        structureValidated = false;
        structureDimension = "";
        structureMin = 0L;
        structureMax = 0L;
        structureValidatedAt = 0L;
        structureProfile = GeometryProfile.HOLLOW_CUBOID.name();
        installedComponents.clear();
        lastStateReason = boundedString(reason, "structure.invalidated");
        setChangedAndSync();
    }

    private static boolean isValidBounds(BlockPos min, BlockPos max) {
        int width = max.getX() - min.getX() + 1;
        int height = max.getY() - min.getY() + 1;
        int depth = max.getZ() - min.getZ() + 1;
        return width >= StructureValidator.MIN_SIZE && height >= StructureValidator.MIN_SIZE
                && depth >= StructureValidator.MIN_SIZE
                && width <= StructureValidator.MAX_SIZE && height <= StructureValidator.MAX_SIZE
                && depth <= StructureValidator.MAX_SIZE;
    }

    private static boolean contains(BlockPos min, BlockPos max, BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    private boolean hasValidSavedStructure() {
        if (structureDimension.isBlank()) {
            return false;
        }
        BlockPos min = BlockPos.of(structureMin);
        BlockPos max = BlockPos.of(structureMax);
        if (!isValidBounds(min, max) || !contains(min, max, worldPosition)) {
            return false;
        }
        try {
            GeometryProfile.valueOf(structureProfile);
            return true;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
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
        tag.putInt("StoredEnergy", energyBuffer.getStored());
        tag.putInt("EnergyCapacity", energyBuffer.getCapacity());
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

        tag.putBoolean("StructureValidated", structureValidated);
        tag.putString("StructureDimension", structureDimension);
        tag.putLong("StructureMin", structureMin);
        tag.putLong("StructureMax", structureMax);
        tag.putString("StructureProfile", structureProfile);
        tag.putLong("StructureValidatedAt", structureValidatedAt);
        ListTag componentList = new ListTag();
        for (Map.Entry<String, Integer> entry : installedComponents.entrySet()) {
            CompoundTag component = new CompoundTag();
            component.putString("Id", entry.getKey());
            component.putInt("Count", entry.getValue());
            componentList.add(component);
        }
        tag.put("InstalledComponents", componentList);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);

        int savedVersion = tag.contains("DataVersion") ? tag.getInt("DataVersion") : 0;
        if (savedVersion > DATA_VERSION) {
            // Never interpret fields written by a schema this version does not
            // understand. Preserve the constructor-generated identity and reset
            // gameplay state to safe defaults.
            machineState = MachineState.IDLE;
            lastStateReason = "machine.schema_future";
            energyBuffer.loadStored(0);
            chargeProgress = 0;
            operationProgress = 0;
            cooldownUntilGameTime = 0L;
            lastCommittedEventId = null;
            recentEvents.clear();
            structureValidated = false;
            structureDimension = "";
            structureMin = 0L;
            structureMax = 0L;
            structureProfile = GeometryProfile.HOLLOW_CUBOID.name();
            structureValidatedAt = 0L;
            installedComponents.clear();
            return;
        }

        // A missing UUID indicates an older or incomplete save. Keep the
        // constructor-generated identity rather than sharing a default UUID.
        if (tag.hasUUID("MachineId")) {
            machineId = tag.getUUID("MachineId");
        }

        machineState = MachineState.fromSerializedName(tag.getString("MachineState"));
        lastStateReason = boundedString(tag.getString("LastStateReason"), "machine.loaded");
        // Capacity is owned by current gameplay defaults; old saves may carry
        // a previous capacity, so their stored value is safely clamped.
        energyBuffer.loadStored(clamp(tag.getInt("StoredEnergy"), 0, energyBuffer.getCapacity()));
        chargeProgress = clamp(tag.getInt("ChargeProgress"), 0, 100_000);
        operationProgress = clamp(tag.getInt("OperationProgress"), 0, 100_000);
        cooldownUntilGameTime = Math.max(0L, tag.getLong("CooldownUntilGameTime"));
        lastCommittedEventId = tag.hasUUID("LastCommittedEventId")
                ? tag.getUUID("LastCommittedEventId")
                : null;

        structureValidated = tag.getBoolean("StructureValidated");
        structureDimension = boundedString(tag.getString("StructureDimension"), "");
        structureMin = tag.getLong("StructureMin");
        structureMax = tag.getLong("StructureMax");
        structureProfile = boundedString(
                tag.getString("StructureProfile"), GeometryProfile.HOLLOW_CUBOID.name()
        );
        structureValidatedAt = Math.max(0L, tag.getLong("StructureValidatedAt"));
        installedComponents.clear();
        if (tag.contains("InstalledComponents", Tag.TAG_LIST)) {
            ListTag componentList = tag.getList("InstalledComponents", Tag.TAG_COMPOUND);
            int limit = Math.min(componentList.size(), 32);
            for (int i = 0; i < limit; i++) {
                CompoundTag component = componentList.getCompound(i);
                String id = component.getString("Id");
                int count = component.getInt("Count");
                if (!id.isBlank() && count > 0) {
                    installedComponents.put(
                            boundedString(id, "beyondlimits:unknown_component"),
                            clamp(count, 0, 4096)
                    );
                }
            }
        }
        if (structureValidated && !hasValidSavedStructure()) {
            structureValidated = false;
            installedComponents.clear();
        }

        recentEvents.clear();
        if (tag.contains("RecentEvents", Tag.TAG_LIST)) {
            ListTag eventList = tag.getList("RecentEvents", Tag.TAG_STRING);
            int start = Math.max(0, eventList.size() - MAX_EVENT_HISTORY);
            for (int i = start; i < eventList.size(); i++) {
                String value = eventList.getString(i);
                if (!value.isBlank()) {
                    recentEvents.add(boundedString(value, "machine.event"));
                }
            }
        }
    }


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
