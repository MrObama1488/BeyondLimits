# Gameplay Stage 4 Report — Energy System Foundation

Status: initial energy-system foundation implemented; end-to-end generation and network operation remain incomplete.

## Implemented

- Added `MachineEnergyBuffer`, a bounded integer store with capacity clamps, receive/extract limits, simulation support, persistence restoration and transfer-refund support.
- Added `MachineEnergyNode` as the contract for machine energy endpoints. Nodes explicitly opt into extraction; input-only controllers cannot accidentally form energy ping-pong loops.
- Added `MachineEnergyConfig` with centralized gameplay defaults:
  - console capacity: 100,000 units;
  - console receive limit: 2,000 units per operation;
  - console extract limit: 2,000 units per operation (the console itself does not export);
  - network edge budget: 1,000 units per transfer operation.
- Added `EnergyTransferService` for adjacent-node transfers. It checks server-side loaded chunks, never forces chunk loads, simulates both endpoints before commit, applies a bounded edge budget, and refunds any unaccepted remainder.
- Integrated the Effect Console with the buffer. It is an input-only sink, rejects client-side mutations, persists stored energy, synchronizes accepted energy changes, and exposes an explicit atomic `consumeMachineEnergy` operation.
- Existing saves remain readable: the saved energy amount is clamped to the current capacity. The current gameplay capacity is authoritative.
- Added NeoForge GameTest coverage for bounded energy simulation/commit, input-only behavior, successful consumption, and rejected unaffordable consumption. The controller GameTests also cover safe fallback for unsupported future save schemas.

## Files created or changed

- `src/main/java/dev/beyondlimits/machine/MachineEnergyBuffer.java`
- `src/main/java/dev/beyondlimits/machine/MachineEnergyNode.java`
- `src/main/java/dev/beyondlimits/machine/MachineEnergyConfig.java`
- `src/main/java/dev/beyondlimits/machine/EnergyTransferService.java`
- `src/main/java/dev/beyondlimits/block/entity/EffectConsoleBlockEntity.java`

## Explicitly not implemented yet

- No registered energy-core, relay or capacitor blocks exist yet; their IDs remain subject to 3D Art review from Stage 3.
- No generator or source node currently produces energy.
- The transfer service is a reusable primitive and is not yet attached to a server tick dispatcher or a registered source node.
- No automatic charging-state progression, overload gameplay, energy UI, or config-file integration is claimed.
- Per-tick network scheduling and multi-source fairness still need to be added when actual energy nodes are registered.
- Runtime save/reload and multiplayer behavior remain QA tasks. The current GameTest suite does not yet exercise a real source-to-consumer network transfer.

## Integration contract for Gameplay / Code 2

- Future source blocks implement `MachineEnergyNode`, provide a `MachineEnergyBuffer`, and override `canExtractMachineEnergy()` to return true.
- Consumer blocks keep `canReceiveMachineEnergy()` enabled and use the explicit consumption method for gameplay costs.
- The server-side tick owner should call `EnergyTransferService.transferFrom(serverLevel, sourcePos)` at most once per source per game tick, after verifying the source is loaded.
- Client UI should read the controller snapshot; it must not mutate energy.
- No new packet is required for this foundation; the controller already synchronizes its Block Entity update data.

## Build and QA

Build status is pending the current GitHub Actions run. A successful Gradle build will confirm compilation and packaging only; it will not prove in-game generation, network balancing, or multiplayer correctness.
