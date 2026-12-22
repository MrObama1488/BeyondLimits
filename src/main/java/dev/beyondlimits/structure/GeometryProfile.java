package dev.beyondlimits.structure;

/**
 * Reusable geometry/occupancy rules for casing-based machine structures.
 *
 * Profiles describe occupancy, not block IDs. The coordinate-aware overload
 * lets a profile add internal structural features without changing the scan
 * traversal or breaking callers of the original boundary-only API.
 */
public enum GeometryProfile {
    /** Reinforced casing on all six faces; the inner volume must be air. */
    HOLLOW_CUBOID {
        @Override
        public boolean requiresCasing(boolean boundary) {
            return boundary;
        }

        @Override
        public int interiorVolume(int width, int height, int depth) {
            return Math.max(0, width - 2)
                    * Math.max(0, height - 2)
                    * Math.max(0, depth - 2);
        }
    },

    /** Every block in the cuboid must be reinforced casing. */
    SOLID_CUBOID {
        @Override
        public boolean requiresCasing(boolean boundary) {
            return true;
        }

        @Override
        public int interiorVolume(int width, int height, int depth) {
            return 0;
        }
    },

    /**
     * Hollow chamber with an additional reinforced floor one block above
     * the bottom shell. The floor spans only the inner X/Z area.
     */
    RAISED_FLOOR_CUBOID {
        @Override
        public boolean requiresCasing(boolean boundary) {
            return boundary;
        }

        @Override
        public boolean requiresCasing(
                boolean boundary,
                int relativeX,
                int relativeY,
                int relativeZ,
                int width,
                int height,
                int depth
        ) {
            boolean innerFloor = relativeY == 1
                    && relativeX > 0 && relativeX < width - 1
                    && relativeZ > 0 && relativeZ < depth - 1;
            return boundary || innerFloor;
        }

        @Override
        public int interiorVolume(int width, int height, int depth) {
            return Math.max(0, width - 2)
                    * Math.max(0, height - 3)
                    * Math.max(0, depth - 2);
        }
    };

    /** Legacy boundary-only rule retained for existing callers. */
    public abstract boolean requiresCasing(boolean boundary);

    /**
     * Coordinate-aware occupancy rule. Existing profiles inherit the legacy
     * behaviour; specialized profiles may add internal casing positions.
     */
    public boolean requiresCasing(
            boolean boundary,
            int relativeX,
            int relativeY,
            int relativeZ,
            int width,
            int height,
            int depth
    ) {
        return requiresCasing(boundary);
    }

    /** Number of positions that are intentionally left empty. */
    public abstract int interiorVolume(int width, int height, int depth);
}
