package dev.beyondlimits.machine;

/**
 * Server-side contract for blocks participating in machine energy networks.
 * A node must explicitly opt into input/output; a controller is input-only by
 * default and therefore cannot accidentally form an energy ping-pong loop.
 */
public interface MachineEnergyNode {
    MachineEnergyBuffer getEnergyBuffer();

    default boolean canReceiveMachineEnergy() {
        return true;
    }

    default boolean canExtractMachineEnergy() {
        return false;
    }

    default int receiveMachineEnergy(int amount, boolean simulate) {
        return canReceiveMachineEnergy() ? getEnergyBuffer().receive(amount, simulate) : 0;
    }

    default int extractMachineEnergy(int amount, boolean simulate) {
        return canExtractMachineEnergy() ? getEnergyBuffer().extract(amount, simulate) : 0;
    }
}
