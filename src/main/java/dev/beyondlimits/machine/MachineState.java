package dev.beyondlimits.machine;

/**
 * Persistent high-level state identifiers for a Beyond Limits machine.
 *
 * <p>Transitions are intentionally owned by the gameplay controller and are
 * introduced in the activation/state-machine stage. This enum only defines
 * the stable serialized vocabulary.</p>
 */
public enum MachineState {
    IDLE,
    ASSEMBLING,
    CHARGING,
    READY,
    ACTIVATING,
    COOLDOWN;

    public static MachineState fromId(int id) {
        MachineState[] values = values();
        return id >= 0 && id < values.length ? values[id] : IDLE;
    }

    public static MachineState fromSerializedName(String name) {
        if (name == null || name.isBlank()) {
            return IDLE;
        }
        try {
            return valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return IDLE;
        }
    }
}
