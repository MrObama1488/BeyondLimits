package dev.beyondlimits.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Stores the most recently validated structure in the world save.
 */
public final class SavedStructureData extends SavedData {
    private static final String DATA_NAME = "beyondlimits_structures";
    private static final String KEY_LAST_SCAN = "last_scan";

    public static final SavedData.Factory<SavedStructureData> FACTORY =
            new SavedData.Factory<>(SavedStructureData::new, SavedStructureData::load, DataFixTypes.LEVEL);

    private LastScan lastScan;

    public SavedStructureData() {
    }

    public static SavedStructureData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public void saveScan(ServerLevel level, BlockPos min, BlockPos max, StructureScanResult result) {
        this.lastScan = new LastScan(
                level.dimension().location().toString(),
                min.asLong(),
                max.asLong(),
                result.width(),
                result.height(),
                result.depth(),
                result.interiorVolume(),
                result.shellBlocks()
        );
        setDirty();
    }

    public LastScan getLastScan() {
        return lastScan;
    }

    public static SavedStructureData load(CompoundTag tag, HolderLookup.Provider registries) {
        SavedStructureData data = new SavedStructureData();
        if (tag.contains(KEY_LAST_SCAN)) {
            CompoundTag scan = tag.getCompound(KEY_LAST_SCAN);
            data.lastScan = new LastScan(
                    scan.getString("dimension"),
                    scan.getLong("min"),
                    scan.getLong("max"),
                    scan.getInt("width"),
                    scan.getInt("height"),
                    scan.getInt("depth"),
                    scan.getInt("interior"),
                    scan.getInt("shell")
            );
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (lastScan != null) {
            CompoundTag scan = new CompoundTag();
            scan.putString("dimension", lastScan.dimension());
            scan.putLong("min", lastScan.min().asLong());
            scan.putLong("max", lastScan.max().asLong());
            scan.putInt("width", lastScan.width());
            scan.putInt("height", lastScan.height());
            scan.putInt("depth", lastScan.depth());
            scan.putInt("interior", lastScan.interiorVolume());
            scan.putInt("shell", lastScan.shellBlocks());
            tag.put(KEY_LAST_SCAN, scan);
        }
        return tag;
    }

    public record LastScan(
            String dimension,
            long min,
            long max,
            int width,
            int height,
            int depth,
            int interiorVolume,
            int shellBlocks
    ) {
        public BlockPos minPos() {
            return BlockPos.of(min);
        }

        public BlockPos maxPos() {
            return BlockPos.of(max);
        }
    }
}
