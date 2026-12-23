# Gameplay Stage 6 Report — Server Tick and Automatic Charge State

Status: server-side controller ticking and automatic charge-state evaluation implemented. This is not yet a complete source network or machine activation.

## Implemented

- Registered a server-only Block Entity ticker for the Effect Console; no client-side ticker is created.
- On each server tick, the controller checks its six immediately adjacent positions only when their chunks are already loaded.
- Adjacent nodes that explicitly allow extraction are dispatched through the existing bounded `EnergyTransferService`. The console remains input-only.
- Added a centralized `CONSOLE_READY_THRESHOLD` (80,000 game energy units).
- A validated controller with partial stored energy enters `CHARGING`; it reaches `READY` at the threshold. Charge progress is derived from stored energy and synchronized through the existing Block Entity/menu snapshot path.
- A controller without a validated structure remains `IDLE`; an active activation state is not overwritten by charge evaluation, and an unexpired cooldown is preserved.
- Added a NeoForge GameTest for automatic CHARGING/READY transitions and progress calculation.

## Files changed

- `src/main/java/dev/beyondlimits/block/EffectConsoleBlock.java`
- `src/main/java/dev/beyondlimits/block/entity/EffectConsoleBlockEntity.java`
- `src/main/java/dev/beyondlimits/machine/MachineEnergyConfig.java`
- `src/main/java/dev/beyondlimits/gametest/GameplayControllerGameTests.java`

## Explicit limitations

- No actual energy source, relay, capacitor, or generator block is registered yet; the 3D Art review/asset handoff remains a prerequisite.
- Network discovery currently covers only six immediately adjacent positions, not multi-block relay paths.
- The controller tick does not perform a full structure rescan each tick. Structure invalidation/revalidation is still a separate task, and activation must revalidate before committing.
- No activation transition, activation cost, cooldown initiation, overload gameplay, or world consequences are added here.
- Energy defaults remain Java constants; config-file integration is pending.
- No fairness guarantee exists yet for a source adjacent to multiple consumers; a central scheduler is required when the actual source blocks are introduced.

## Validation

The source changes require the Java 21 Gradle build and NeoForge GameTest workflow. Do not treat this stage as validated until CI completes on the resulting commit.
