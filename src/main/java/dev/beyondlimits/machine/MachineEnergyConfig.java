package dev.beyondlimits.machine;

/**
 * Central gameplay defaults for the first energy-network slice.
 * Values are game-balance units, not real-world power measurements.
 * Configuration-file integration is intentionally deferred.
 */
public final class MachineEnergyConfig {
    public static final int CONSOLE_CAPACITY = 100_000;
    public static final int CONSOLE_MAX_RECEIVE_PER_TICK = 2_000;
    public static final int CONSOLE_MAX_EXTRACT_PER_TICK = 2_000;
    public static final int NETWORK_TRANSFER_PER_EDGE_PER_TICK = 1_000;
    /** Stored energy at which the controller reports READY. */
    public static final int CONSOLE_READY_THRESHOLD = 80_000;

    private MachineEnergyConfig() {
    }
}
