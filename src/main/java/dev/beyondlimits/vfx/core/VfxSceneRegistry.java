package dev.beyondlimits.vfx.core;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Registry of reusable scene definitions. Register definitions during setup, then treat as read-only. */
public final class VfxSceneRegistry {
    private final Map<String, VfxSceneDefinition> definitions = new LinkedHashMap<>();
    private boolean frozen;

    public synchronized void register(VfxSceneDefinition definition) {
        if (frozen) throw new IllegalStateException("VFX scene registry is frozen");
        if (definition == null) throw new IllegalArgumentException("Scene definition must not be null");
        VfxSceneDefinition previous = definitions.putIfAbsent(definition.id(), definition);
        if (previous != null) {
            throw new IllegalArgumentException("Duplicate VFX scene id: " + definition.id());
        }
    }

    /** Prevents late registration once engine setup has completed. */
    public synchronized void freeze() {
        frozen = true;
    }

    public synchronized boolean isFrozen() {
        return frozen;
    }

    public synchronized Optional<VfxSceneDefinition> find(String id) {
        return Optional.ofNullable(definitions.get(id));
    }

    public synchronized Collection<VfxSceneDefinition> definitions() {
        return Collections.unmodifiableList(java.util.List.copyOf(definitions.values()));
    }
}
