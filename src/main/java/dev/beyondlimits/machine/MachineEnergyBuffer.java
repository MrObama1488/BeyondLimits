package dev.beyondlimits.machine;

/**
 * Bounded integer energy storage. All mutations are explicit and support
 * simulation so transfer code can validate both ends before committing.
 */
public final class MachineEnergyBuffer {
    private final int capacity;
    private final int maxReceive;
    private final int maxExtract;
    private int stored;

    public MachineEnergyBuffer(int capacity, int maxReceive, int maxExtract) {
        if (capacity < 1 || maxReceive < 1 || maxExtract < 1) {
            throw new IllegalArgumentException("Energy limits must be positive");
        }
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
    }

    public int getStored() {
        return stored;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getMaxReceive() {
        return maxReceive;
    }

    public int getMaxExtract() {
        return maxExtract;
    }

    public int getAvailableSpace() {
        return capacity - stored;
    }

    public int receive(int amount, boolean simulate) {
        if (amount <= 0) return 0;
        int accepted = Math.min(amount, Math.min(maxReceive, getAvailableSpace()));
        if (!simulate) stored += accepted;
        return accepted;
    }

    public int extract(int amount, boolean simulate) {
        if (amount <= 0) return 0;
        int extracted = Math.min(amount, Math.min(maxExtract, stored));
        if (!simulate) stored -= extracted;
        return extracted;
    }

    /** Atomically consumes an operation cost without applying network export limits. */
    public boolean consume(int amount) {
        if (amount <= 0 || amount > stored) return false;
        stored -= amount;
        return true;
    }

    /** Restores persisted or transaction-refund energy without tick limits. */
    public void loadStored(int amount) {
        stored = Math.max(0, Math.min(capacity, amount));
    }

    /** Returns energy from an aborted transfer, never exceeding capacity. */
    public int refund(int amount) {
        if (amount <= 0) return 0;
        int restored = Math.min(amount, getAvailableSpace());
        stored += restored;
        return restored;
    }

}
