package dev.beyondlimits.vfx.core;

/**
 * Runtime clock for one scene playback.
 * The caller supplies authoritative elapsed game ticks; this class does not own a game loop.
 */
public final class VfxSceneInstance {
    private final VfxSceneDefinition definition;
    private final long seed;
    private final long startGameTime;

    public VfxSceneInstance(VfxSceneDefinition definition, long seed, long startGameTime) {
        if (definition == null) throw new IllegalArgumentException("Scene definition must not be null");
        if (startGameTime < 0) throw new IllegalArgumentException("Start game time must not be negative");
        this.definition = definition;
        this.seed = seed;
        this.startGameTime = startGameTime;
    }

    public VfxSceneDefinition definition() { return definition; }
    public long seed() { return seed; }
    public long startGameTime() { return startGameTime; }

    public int elapsedTicks(long gameTime) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, gameTime - startGameTime));
    }

    public boolean isComplete(long gameTime) {
        return definition.timeline().isComplete(elapsedTicks(gameTime));
    }
}
