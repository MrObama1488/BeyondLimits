package dev.beyondlimits.machine;

/**
 * Central gameplay defaults for the first energy-network slice.
 * These are game-balance units, not real-world power measurements.
 * They will become user-configurable when the mod config surface is wired.
 */
public final class MachineEnergyConfig {
    public static final int CONSOLE_CAPACITY = 100_000;
    public static final int CONSOLE_MAX_RECEIVE_PER_TICK = 2_000;
    public static final int CONSOLE_MAX_EXTRACT_PER_TICK = 2_000;
    public static final int NETWORK_TRANSFER_PER_EDGE_PER_TICK = 1_000;

    private MachineEnergyConfig() {
    }
}
