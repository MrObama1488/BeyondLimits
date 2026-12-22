# Gameplay ↔ VFX Integration Test Matrix

Target: Minecraft 1.21.1, NeoForge 21.1.172, Java 21.

Status: test plan only. The current branch has no `src/test` source set and no configured JUnit or NeoForge GameTest task. The cases below are not claimed as executed.

## Trigger validation

| Case | Setup | Expected result | Required observation |
|---|---|---|---|
| Valid machine | Loaded, saved, unchanged machine bounds; console at its required interior position | `STARTED` | One scene-start payload per eligible player |
| Missing scan | Console exists but no saved scan contains it | `NO_SAVED_STRUCTURE` | No payload and no cooldown claim |
| Wrong block | Saved scan exists but console position no longer contains Effect Console | `INVALID_CONSOLE` | No payload |
| Invalid profile | Profile outside 0–2 | `INVALID_PROFILE` | No payload |
| Unknown saved geometry | Persisted profile name is not recognized | `UNKNOWN_STRUCTURE_PROFILE` | No payload |
| Damaged structure | Replace a required casing/component block after scanning | `STRUCTURE_INVALID` | No payload |
| Unloaded structure chunk | At least one saved-bound chunk is unloaded | `UNLOADED_STRUCTURE_CHUNK` | No forced chunk load; no payload |
| No audience | No player is within the configured radius in this ServerLevel | `NO_RECIPIENTS` | No cooldown claim |
| Cooldown | Repeat valid request at the same console before 40 ticks elapse | `COOLDOWN` | Second request emits no payload |
| Cooldown expiry | Repeat after at least 40 ticks | `STARTED` | New scene event |

## Audience and dimension isolation

- A player at or inside the configured spherical radius receives exactly one start payload.
- A player outside the radius receives none.
- Players in another dimension never receive the event.
- A player joining after dispatch does not receive a historical start event.
- Multiple consoles maintain independent cooldown keys.
- Multiple dimensions keep independent saved scan records and runtime cooldown maps.

## Persistence and scanner regression

- Save and reload a world containing several scanned machines; each console resolves only a scan whose bounds contain its position in the matching dimension.
- Verify legacy single-scan NBT migrates and remains readable.
- Verify the 256-record cap removes the oldest scan without disturbing newer records.
- Verify ordinary Surveyor scanning still uses the legacy hollow-cuboid profile.
- Verify Shift-scanning still requires the raised floor and one interior Effect Console.
- Verify scanning and trigger revalidation never force-load an unloaded chunk.

## Client runtime checks

- Confirm all three scene IDs are registered before the registry is frozen.
- Confirm the selected block-state profile maps to the matching scene ID.
- Confirm client dimension filtering rejects mismatched events.
- Confirm world change and disconnect clear transient scene state.
- Confirm each scene completes on its registered timeline and active-scene capacity remains bounded.

## Execution gates

1. **Build:** Gradle build succeeds on Java 21.
2. **Automated:** add executable tests only after choosing a compatible NeoForge 1.21.1 test harness; do not treat documentation checks as tests.
3. **Dedicated server:** run trigger, persistence, audience and dimension cases on a dedicated server with at least two clients.
4. **Visual:** capture each profile in Minecraft and review scene timing, silhouette, transitions and rendering artifacts.
5. **Performance:** measure client frame time and memory for LOW, MEDIUM, HIGH and ULTRA.

A successful build is not evidence that multiplayer behavior, in-game visuals or performance have passed.
