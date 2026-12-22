package dev.beyondlimits.vfx.core;

/**
 * Runtime state for one scene playback, including its world-space placement.
 * The caller supplies authoritative elapsed game ticks; this class does not own a game loop.
 */
public final class VfxSceneInstance {
    private final VfxSceneDefinition definition;
    private final long seed;
    private final long startGameTime;
    private final String dimensionId;
    private final double x;
    private final double y;
    private final double z;

    public VfxSceneInstance(VfxSceneDefinition definition, long seed, long startGameTime) {
        this(definition, seed, startGameTime, "", 0.0D, 0.0D, 0.0D);
    }

    public VfxSceneInstance(
            VfxSceneDefinition definition, long seed, long startGameTime,
            String dimensionId, double x, double y, double z) {
        if (definition == null) throw new IllegalArgumentException("Scene definition must not be null");
        if (startGameTime < 0L) throw new IllegalArgumentException("Start game time must not be negative");
        if (dimensionId == null) throw new IllegalArgumentException("Dimension id must not be null");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Scene origin must contain finite coordinates");
        }
        this.definition = definition;
        this.seed = seed;
        this.startGameTime = startGameTime;
        this.dimensionId = dimensionId;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public VfxSceneDefinition definition() { return definition; }
    public long seed() { return seed; }
    public long startGameTime() { return startGameTime; }
    public String dimensionId() { return dimensionId; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }

    public int elapsedTicks(long gameTime) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, gameTime - startGameTime));
    }

    public boolean isComplete(long gameTime) {
        return definition.timeline().isComplete(elapsedTicks(gameTime));
    }
}
