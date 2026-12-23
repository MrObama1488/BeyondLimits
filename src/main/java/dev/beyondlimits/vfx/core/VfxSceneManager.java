package dev.beyondlimits.vfx.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Bounded lifecycle owner for active scene instances.
 * It deliberately has no Minecraft/client dependencies; the caller supplies game time.
 */
public final class VfxSceneManager {
    private final int capacity;
    private final Map<Long, VfxSceneInstance> activeScenes = new LinkedHashMap<>();
    private long nextHandle = 1L;

    public VfxSceneManager(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Scene capacity must be positive");
        this.capacity = capacity;
    }

    /** Starts a scene without a world-space placement (useful for pure timeline tests). */
    public synchronized Optional<Long> start(
            VfxSceneDefinition definition, long seed, long startGameTime) {
        return start(definition, seed, startGameTime, "", 0.0D, 0.0D, 0.0D);
    }

    /** Starts a placed scene, returning empty when the active-scene budget is exhausted. */
    public synchronized Optional<Long> start(
            VfxSceneDefinition definition, long seed, long startGameTime,
            String dimensionId, double x, double y, double z) {
        if (definition == null) throw new IllegalArgumentException("Scene definition must not be null");
        if (activeScenes.size() >= capacity) return Optional.empty();

        long handle = nextHandle++;
        if (nextHandle <= 0L) nextHandle = 1L;
        while (activeScenes.containsKey(handle)) {
            handle = nextHandle++;
            if (nextHandle <= 0L) nextHandle = 1L;
        }
        activeScenes.put(handle, new VfxSceneInstance(
                definition, seed, startGameTime, dimensionId, x, y, z));
        return Optional.of(handle);
    }

    public synchronized boolean stop(long handle) {
        return activeScenes.remove(handle) != null;
    }

    /** Removes completed scenes and returns the number removed. */
    public synchronized int tick(long gameTime) {
        int before = activeScenes.size();
        activeScenes.values().removeIf(scene -> scene.isComplete(gameTime));
        return before - activeScenes.size();
    }

    public synchronized Optional<VfxSceneInstance> find(long handle) {
        return Optional.ofNullable(activeScenes.get(handle));
    }

    public synchronized List<ActiveScene> snapshot(long gameTime) {
        List<ActiveScene> snapshot = new ArrayList<>(activeScenes.size());
        activeScenes.forEach((handle, scene) -> {
            if (!scene.isComplete(gameTime)) {
                snapshot.add(new ActiveScene(handle, scene, scene.elapsedTicks(gameTime)));
            }
        });
        return List.copyOf(snapshot);
    }

    /** Immediately removes every active scene, used when the client world is replaced. */
    public synchronized void clear() {
        activeScenes.clear();
    }

    public synchronized int activeCount() {
        return activeScenes.size();
    }

    public int capacity() {
        return capacity;
    }

    public record ActiveScene(long handle, VfxSceneInstance instance, int elapsedTicks) {}
}
