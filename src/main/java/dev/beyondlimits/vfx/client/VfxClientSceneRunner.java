package dev.beyondlimits.vfx.client;

import dev.beyondlimits.vfx.config.VfxQuality;
import dev.beyondlimits.vfx.core.VfxSceneDefinition;
import dev.beyondlimits.vfx.core.VfxSceneInstance;
import dev.beyondlimits.vfx.core.VfxSceneManager;
import dev.beyondlimits.vfx.core.VfxSceneStartEvent;
import dev.beyondlimits.vfx.core.VfxSceneRegistry;
import dev.beyondlimits.vfx.core.VfxTimeline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Client-side scene playback coordinator.
 *
 * This class intentionally has no Minecraft rendering imports: a NeoForge client event
 * adapter can feed it game time and translate frames into particles, light and camera work.
 */
public final class VfxClientSceneRunner {
    private final VfxSceneRegistry registry;
    private final VfxSceneManager scenes;
    private VfxQuality quality;

    public VfxClientSceneRunner(VfxSceneRegistry registry, int maxActiveScenes, VfxQuality quality) {
        if (registry == null) throw new IllegalArgumentException("Scene registry must not be null");
        if (quality == null) throw new IllegalArgumentException("VFX quality must not be null");
        this.registry = registry;
        this.scenes = new VfxSceneManager(maxActiveScenes);
        this.quality = quality;
    }

    /** Starts a registered scene; unknown ids and exhausted budgets are reported as empty. */
    public synchronized Optional<Long> play(String sceneId, long seed, long clientGameTime) {
        Optional<VfxSceneDefinition> definition = registry.find(sceneId);
        if (definition.isEmpty()) return Optional.empty();
        return scenes.start(definition.get(), seed, clientGameTime);
    }

    /**
     * Accepts a compact server scene-start event only in the matching dimension.
     * Playback uses the server's start time so late packets catch up deterministically.
     */
    public synchronized Optional<Long> accept(VfxSceneStartEvent event, String currentDimensionId,
                                                   long clientGameTime) {
        if (event == null || currentDimensionId == null
                || !event.dimensionId().equals(currentDimensionId)) {
            return Optional.empty();
        }
        Optional<VfxSceneDefinition> definition = registry.find(event.sceneId());
        if (definition.isEmpty()) return Optional.empty();

        // A delayed START must not occupy a bounded scene slot after its entire
        // timeline has elapsed. Clamp future timestamps to zero elapsed; for
        // non-negative game times, this subtraction cannot overflow.
        long elapsedTicks = clientGameTime >= event.startGameTime()
                ? clientGameTime - event.startGameTime()
                : 0L;
        if (elapsedTicks >= definition.get().timeline().durationTicks()) {
            return Optional.empty();
        }

        return scenes.start(definition.get(), event.seed(), event.startGameTime(),
                event.dimensionId(), event.x(), event.y(), event.z());
    }

    public synchronized boolean stop(long handle) {
        return scenes.stop(handle);
    }

    /** Quality changes are local and never alter server-side scene timing. */
    public synchronized void setQuality(VfxQuality quality) {
        if (quality == null) throw new IllegalArgumentException("VFX quality must not be null");
        this.quality = quality;
    }

    public synchronized VfxQuality quality() {
        return quality;
    }

    /** Exact-tick convenience overload for simulation and tests. */
    public synchronized List<SceneFrame> collectFrames(long clientGameTime) {
        return collectFrames(clientGameTime, 0.0F);
    }

    /**
     * Advances playback and samples active phases at a fractional render time.
     * partialTick is clamped to [0, 1], allowing smooth interpolation without changing
     * authoritative scene time or mutating the underlying timeline.
     */
    public synchronized List<SceneFrame> collectFrames(long clientGameTime, float partialTick) {
        scenes.tick(clientGameTime);
        float interpolation = Float.isFinite(partialTick)
                ? Math.max(0.0F, Math.min(1.0F, partialTick))
                : 0.0F;
        List<SceneFrame> frames = new ArrayList<>();
        for (VfxSceneManager.ActiveScene active : scenes.snapshot(clientGameTime)) {
            VfxSceneInstance instance = active.instance();
            float fractionalElapsed = active.elapsedTicks() + interpolation;
            List<VfxTimeline.ActivePhase> activePhases = new ArrayList<>(
                    instance.definition().timeline().activeAt(fractionalElapsed));
            // When quality is constrained, prefer the newest phase so the current beat
            // remains visible instead of allowing an older overlapping layer to mask it.
            activePhases.sort(Comparator.comparingInt(
                    (VfxTimeline.ActivePhase phase) -> phase.phase().startTick()).reversed());
            int renderedLayers = 0;
            for (VfxTimeline.ActivePhase phase : activePhases) {
                if (renderedLayers >= quality.maxConcurrentLayers()) break;
                long phaseSeed = mixSeed(instance.seed(), phase.phase().id().hashCode());
                frames.add(new SceneFrame(
                        active.handle(),
                        instance.definition().id(),
                        instance.dimensionId(),
                        instance.x(),
                        instance.y(),
                        instance.z(),
                        phase.phase().id(),
                        phase.progress(),
                        fractionalElapsed,
                        phaseSeed,
                        quality));
                renderedLayers++;
            }
        }
        return List.copyOf(frames);
    }

    /** Drops all playback state when the owning client world changes or disconnects. */
    public synchronized void reset() {
        scenes.clear();
    }

    public synchronized int activeSceneCount() {
        return scenes.activeCount();
    }

    private static long mixSeed(long seed, int salt) {
        long value = seed ^ (salt * 0x9E3779B97F4A7C15L);
        value ^= value >>> 30;
        value *= 0xBF58476D1CE4E5B9L;
        value ^= value >>> 27;
        value *= 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    /** A stable, immutable description of one active phase for the render adapter. */
    public record SceneFrame(
            long handle,
            String sceneId,
            String dimensionId,
            double x,
            double y,
            double z,
            String phaseId,
            float progress,
            float elapsedTicks,
            long deterministicSeed,
            VfxQuality quality) {}
}
