package dev.beyondlimits.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Stores validated structures in the world save, independently for each machine.
 */
public final class SavedStructureData extends SavedData {
    private static final String DATA_NAME = "beyondlimits_structures";
    private static final String KEY_LAST_SCAN = "last_scan";
    private static final String KEY_SCANS = "scans";
    private static final int MAX_SAVED_SCANS = 256;

    public static final SavedData.Factory<SavedStructureData> FACTORY =
            new SavedData.Factory<>(SavedStructureData::new, SavedStructureData::load, DataFixTypes.LEVEL);

    // Insertion order is also recency order. Re-scanning a structure moves it to the end.
    private final Map<String, LastScan> scans = new LinkedHashMap<>();

    public SavedStructureData() {
    }

    public static SavedStructureData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public void saveScan(ServerLevel level, BlockPos min, BlockPos max, StructureScanResult result) {
        saveScan(level, min, max, result, GeometryProfile.HOLLOW_CUBOID);
    }

    public void saveScan(
            ServerLevel level,
            BlockPos min,
            BlockPos max,
            StructureScanResult result,
            GeometryProfile profile
    ) {
        LastScan scan = new LastScan(
                level.dimension().location().toString(),
                min.asLong(),
                max.asLong(),
                result.width(),
                result.height(),
                result.depth(),
                result.interiorVolume(),
                result.shellBlocks(),
                profile.name()
        );
        String key = key(scan);
        scans.remove(key);
        scans.put(key, scan);
        while (scans.size() > MAX_SAVED_SCANS) {
            scans.remove(scans.keySet().iterator().next());
        }
        setDirty();
    }

    /** Returns the most recently saved scan, retained for older callers. */
    public LastScan getLastScan() {
        LastScan latest = null;
        for (LastScan scan : scans.values()) {
            latest = scan;
        }
        return latest;
    }

    /**
     * Finds the most recently scanned structure containing the supplied block position.
     * Dimension is part of the match so coordinates in different dimensions cannot collide.
     */
    public LastScan getScanContaining(String dimension, BlockPos position) {
        LastScan match = null;
        for (LastScan scan : scans.values()) {
            if (!scan.dimension().equals(dimension)) {
                continue;
            }
            BlockPos min = scan.minPos();
            BlockPos max = scan.maxPos();
            if (position.getX() >= min.getX() && position.getX() <= max.getX()
                    && position.getY() >= min.getY() && position.getY() <= max.getY()
                    && position.getZ() >= min.getZ() && position.getZ() <= max.getZ()) {
                match = scan;
            }
        }
        return match;
    }

    private static String key(LastScan scan) {
        return scan.dimension() + ":" + scan.min() + ":" + scan.max();
    }

    public static SavedStructureData load(CompoundTag tag, HolderLookup.Provider registries) {
        SavedStructureData data = new SavedStructureData();

        // Read the multi-structure format first.
        if (tag.contains(KEY_SCANS, Tag.TAG_LIST)) {
            ListTag list = tag.getList(KEY_SCANS, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                LastScan scan = readScan(list.getCompound(i));
                data.scans.put(key(scan), scan);
            }
        }

        // Migrate worlds written by the previous single-scan format.
        if (data.scans.isEmpty() && tag.contains(KEY_LAST_SCAN, Tag.TAG_COMPOUND)) {
            LastScan legacy = readScan(tag.getCompound(KEY_LAST_SCAN));
            data.scans.put(key(legacy), legacy);
        }

        while (data.scans.size() > MAX_SAVED_SCANS) {
            data.scans.remove(data.scans.keySet().iterator().next());
        }
        return data;
    }

    private static LastScan readScan(CompoundTag scan) {
        String profile = scan.contains("profile")
                ? scan.getString("profile")
                : GeometryProfile.HOLLOW_CUBOID.name();
        return new LastScan(
                scan.getString("dimension"),
                scan.getLong("min"),
                scan.getLong("max"),
                scan.getInt("width"),
                scan.getInt("height"),
                scan.getInt("depth"),
                scan.getInt("interior"),
                scan.getInt("shell"),
                profile
        );
    }

    private static CompoundTag writeScan(LastScan lastScan) {
        CompoundTag scan = new CompoundTag();
        scan.putString("dimension", lastScan.dimension());
        scan.putLong("min", lastScan.min());
        scan.putLong("max", lastScan.max());
        scan.putInt("width", lastScan.width());
        scan.putInt("height", lastScan.height());
        scan.putInt("depth", lastScan.depth());
        scan.putInt("interior", lastScan.interiorVolume());
        scan.putInt("shell", lastScan.shellBlocks());
        scan.putString("profile", lastScan.profile());
        return scan;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (LastScan scan : scans.values()) {
            list.add(writeScan(scan));
        }
        tag.put(KEY_SCANS, list);

        // Keep the legacy key populated for older tooling and downgrade compatibility.
        LastScan latest = getLastScan();
        if (latest != null) {
            tag.put(KEY_LAST_SCAN, writeScan(latest));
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
            int shellBlocks,
            String profile
    ) {
        /** Backwards-compatible constructor for callers using the original data shape. */
        public LastScan(
                String dimension,
                long min,
                long max,
                int width,
                int height,
                int depth,
                int interiorVolume,
                int shellBlocks
        ) {
            this(dimension, min, max, width, height, depth, interiorVolume, shellBlocks,
                    GeometryProfile.HOLLOW_CUBOID.name());
        }

        public BlockPos minPos() {
            return BlockPos.of(min);
        }

        public BlockPos maxPos() {
            return BlockPos.of(max);
        }
    }
}
