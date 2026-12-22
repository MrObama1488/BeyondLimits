package dev.beyondlimits.structure;

/**
 * Reusable geometry/occupancy rules for casing-based machine structures.
 *
 * Profiles deliberately describe validation rules rather than block IDs, so
 * future machine-specific profiles can share the same safe scan traversal.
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
    };

    public abstract boolean requiresCasing(boolean boundary);

    /** Number of positions that are intentionally left empty. */
    public abstract int interiorVolume(int width, int height, int depth);
}
