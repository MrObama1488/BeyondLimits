# Gameplay Stage 2 Report — Block Entity and Persistence

Status: implementation committed; Gradle build passed on the complete Stage 2 code snapshot.

## Implemented

- Converted `EffectConsoleBlock` into a `BaseEntityBlock` while preserving its existing profile property and menu interaction.
- Added and registered `EffectConsoleBlockEntity` through `ModBlockEntities`.
- Added persistent per-installation UUID identity.
- Added a stable serialized machine state vocabulary: IDLE, ASSEMBLING, CHARGING, READY, ACTIVATING and COOLDOWN.
- Added bounded persistent controller fields for energy/capacity, charge progress, operation progress, cooldown timestamp and last committed event UUID. These are storage fields only; charging and energy transfer are not implemented yet.
- Added a bounded recent-event history (8 entries, each limited to 128 characters).
- Added NBT save/load with safe defaults, range clamping and unknown-state fallback.
- Added Block Entity update tag/packet support.
- Extended the existing menu's read-only data snapshot with controller state and split 32-bit values to avoid narrowing large energy/progress values.
- Refreshes the server-side menu snapshot during normal menu broadcasts with constant-time reads only.

## Files

- `src/main/java/dev/beyondlimits/block/EffectConsoleBlock.java`
- `src/main/java/dev/beyondlimits/block/entity/EffectConsoleBlockEntity.java`
- `src/main/java/dev/beyondlimits/machine/MachineState.java`
- `src/main/java/dev/beyondlimits/registry/ModBlockEntities.java`
- `src/main/java/dev/beyondlimits/BeyondLimits.java`
- `src/main/java/dev/beyondlimits/menu/EffectConsoleMenu.java`
- `.github/workflows/gameplay-core-build.yml`

## Build validation

The first dedicated Java 21 / Gradle 8.10.2 run (#1, Actions run `51182401496`) reached `compileJava` and failed with one error: Minecraft 1.21.1's `BaseEntityBlock` requires a `codec()` implementation.

Corrective commit `28fd97e` added the required `MapCodec` using `simpleCodec(EffectConsoleBlock::new)`.

The follow-up run succeeded: Actions run #2 (`51182685937`) on commit `1e05edb81fe26497918d5023d1530baf99dfea32` completed `gradle build --no-daemon` and uploaded the mod JAR artifact. This validates compilation and packaging for the Stage 2 source snapshot. Dedicated-server startup, in-world save/reload and multiplayer behavior remain untested.

## Not implemented yet

- Energy generation, transfer, extraction, charging and overload behavior.
- Structure-to-controller binding and component inventory.
- Actual state transitions and activation.
- World-event processing or block changes.
- A visual Screen redesign.
- In-game save/reload and multiplayer runtime tests.

## Safety/performance invariants

- No per-tick structure scans.
- No forced chunk loading.
- Machine values are server-owned; menu data is read-only.
- Event history and strings are bounded.
- The VFX renderer and scene manager are not modified.
