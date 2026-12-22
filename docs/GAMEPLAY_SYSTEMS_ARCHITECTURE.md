# Gameplay / Systems Architecture

Target: Minecraft Java 1.21.1, NeoForge 21.1.172, Java 21, mod id `beyondlimits`.

Status: Stage 1 architecture proposal for `gameplay/core-systems`. This document records intended ownership and contracts; it does not claim that the planned systems are implemented.

## 1. Current repository baseline

The implementation branch is based on `gameplay/vfx-engine-integration` so it inherits the current Gameplay structure work and the VFX Engine 2.0 adapter without copying or replacing either subsystem.

Existing reusable gameplay code:
- `StructureValidator`: bounded cuboid validation, chunk-loaded checks, geometry profiles and component placement requirements.
- `GeometryProfile`, `StructureRequirements`, `StructureComponentRule`: reusable structure geometry and component rules.
- `SurveyorItem`: explicit player-triggered connected-casing scan; it does not scan every tick.
- `SavedStructureData`: persistent, dimension-aware saved scan summaries, with a bounded collection and legacy NBT migration.
- `EffectConsoleMenu` and `VfxGameplayTrigger`: server-side menu action and current VFX showcase integration.

Current limitation confirmed in source: `EffectConsoleBlock` is a normal block, not a Block Entity. The menu stores only a visual profile. The existing start action is a showcase preview; it has no machine energy, operation progress, activation transaction, or world-event consequences. This preview must remain labelled as a preview until replaced by real gameplay.

## 2. Ownership boundaries

### Gameplay / Systems owns
- Machine Block Entity state and persistence.
- Structure validation requests and machine-to-component relationships.
- Energy storage, transfer rules, charge progress and overload state.
- Server-authoritative state transitions and activation eligibility.
- A bounded, persistent world-event queue and event deduplication.
- Menu data contracts and player-facing diagnostics.

### VFX Engine 2.0 owns
- Scene registration, client simulation, visual phases, GPU/particle rendering, camera response and visual quality.
- The existing scene-start payload and renderer lifecycle.

Gameplay sends typed, compact event data through the existing VFX integration boundary. Gameplay must not emit particle positions, import client renderer classes, or add another scene manager or renderer.

### Core / Integration owns
- Shared NeoForge registration and networking infrastructure where a cross-department contract is required.
- Common API decisions that affect more than one department.

## 3. Planned package boundaries

- `dev.beyondlimits.machine`: machine identity, controller state, state machine and machine snapshots.
- `dev.beyondlimits.block.entity`: machine controller and optional functional component Block Entities.
- `dev.beyondlimits.energy`: bounded energy storage, transfer interfaces and overload policy.
- `dev.beyondlimits.structure`: existing validator plus machine-specific structure descriptors; preserve existing public entry points.
- `dev.beyondlimits.gameplay`: server-side activation service and VFX adapter.
- `dev.beyondlimits.worldevent`: event policy, persistent event IDs and bounded world-change processing.
- `dev.beyondlimits.menu`: server-authoritative menu data and actions; client Screen remains presentation-only.

These are planned package boundaries, not a claim that the packages or classes already exist.

## 4. Machine controller contract

The machine controller Block Entity is the single authoritative owner of one installation's mutable state. Its persistent snapshot should contain:
- schema version and stable machine UUID;
- machine state and last transition reason;
- validated structure bounds, dimension and geometry profile;
- installed component counts/identifiers and last validation result;
- stored energy, capacity, charge progress and overload status;
- operation progress, cooldown end tick and last committed event UUID;
- bounded recent event messages suitable for the control menu.

NBT loading must validate ranges and tolerate missing fields from older saves. Block Entity update packets/menu data expose only the fields needed by nearby clients; clients never submit authoritative energy, readiness or activation outcomes.

A controller must not force-load chunks. If a required chunk is unavailable, validation/activation returns a typed failure and leaves persistent state unchanged.

## 5. State machine

Canonical states:
`IDLE -> ASSEMBLING -> CHARGING -> READY -> ACTIVATING -> COOLDOWN`.

Rules:
- Entering `ASSEMBLING` is explicit (player request or a known component change), never a full-area scan every tick.
- `ASSEMBLING` becomes `CHARGING` only after a successful, bounded, chunk-safe validation.
- `CHARGING` advances from server-owned energy and configured rates only.
- `READY` requires all construction, energy, safety-policy and cooldown conditions.
- The server revalidates the origin, machine identity, required chunks, structure and energy immediately before committing activation.
- Energy is consumed once as part of the server-side activation transaction; a failed precondition consumes nothing.
- `ACTIVATING` creates one stable event UUID and submits one gameplay event to the world-event processor and one cosmetic scene event to VFX.
- `COOLDOWN` prevents duplicate activation until its persisted deadline is reached.
- Cancellation is supported before the activation transaction commits. After commit, the event processor owns completion; cancellation cannot silently roll back already-applied world changes.
- A recoverable fault records a typed reason and returns to a safe non-active state. Faults never bypass validation.

## 6. Energy contract

Energy values are game-balance units, not real-world physical quantities. All values are configuration-driven and range-checked.

The energy API should expose bounded operations such as capacity, stored amount, simulated receive/extract and committed receive/extract. Transfer must have:
- a per-tick transfer limit;
- deterministic neighbour order;
- no chunk loading;
- no negative storage or overflow;
- server-only mutation;
- persistent storage and explicit overload thresholds.

The initial implementation should keep the API independent of a particular third-party energy capability. NeoForge capability exposure can be added after the internal contract is stable.

## 7. Structure contract

Reuse `StructureValidator` and its geometry/component rule abstractions. Add machine-specific requirements through new descriptors rather than changing the meaning of existing profiles.

Validation is event-driven (survey tool, controller action, or bounded invalidation signal), not a whole-structure scan every tick. Bounds remain constrained by configured maximum dimensions and loaded chunks. The result must report missing, misplaced, incompatible and unavailable components with a stable diagnostic key and optional problem position.

The controller stores its own validated machine reference; the legacy global saved-scan index remains available for existing Surveyor/menu behavior until a migration is reviewed.

## 8. World-event contract

World consequences are separate from VFX and server-authoritative:
- A typed gameplay event carries a stable UUID, dimension, origin, validated machine reference and configured gameplay profile.
- A persistent event ledger rejects an event UUID that has already been committed.
- A policy layer checks dimension, world border, configured radius/volume caps, protected regions where available, and block allow/deny rules before mutation.
- World changes are processed in small, configurable batches on the server thread. Never mutate Minecraft world state from a worker thread.
- Each batch checks that its target chunk is already loaded. Unavailable chunks are deferred or cause a safe stop according to policy; they are never force-loaded.
- Progress and applied positions are persisted so a restart cannot replay already-applied changes.
- The maximum affected volume and per-tick work budget are configuration-controlled. The system never searches or modifies an unbounded area.
- VFX debris and scene timing are cosmetic notifications of accepted gameplay events, not the source of world mutation.

## 9. Menu and networking contract

The existing Effect Console menu remains the player entry point during migration. It should evolve to display:
- state, energy/capacity, component status, structure validity, operation progress, readiness, warnings and recent events.

All actions are validated on the server against the actual open menu, distance, block identity and machine UUID. Client-supplied values are requests only. Use bounded menu data for simple integers and a typed payload only where the data cannot be represented safely by menu slots.

Do not expose mutable internal NBT or accept client-authored state transitions.

## 10. Performance and lifecycle invariants

- No large-area scan every tick.
- No forced chunk loads.
- No unbounded queue, history, active-event set or saved-machine collection.
- World mutation remains on the server thread and is rate-limited per tick.
- Per-machine tick work is constant/bounded and only runs while an operation is active.
- Unloaded controller chunks pause machine processing naturally; persisted deadlines are reconciled on reload.
- All persistent data has a schema version and bounded collection sizes.
- Client rendering remains entirely within VFX Engine 2.0.

## 11. Implementation sequence

1. **Stage 1 — audit and architecture:** complete repository/PR audit, define ownership and contracts. (This document.)
2. **Stage 2 — Block Entity and persistence:** register the controller Block Entity, persist a versioned machine snapshot and sync a read-only menu snapshot.
3. **Stage 3 — modular construction:** bind the controller to validated bounds, component descriptors, placement checks and diagnostics.
4. **Stage 4 — energy:** implement storage, transfer, charging and overload handling with configurable game units.
5. **Stage 5 — control UI:** display machine state and server-authoritative actions.
6. **Stage 6 — activation:** implement guarded state transitions, cancellation before commit, unique event identity and VFX notification.
7. **Stage 7 — world consequences:** add protected-area policy, persistent deduplication and bounded server-thread processing.
8. **Stage 8 — VFX integration:** replace preview-only coupling with typed gameplay-event presentation while preserving VFX ownership.
9. **Stage 9 — QA:** build, save/reload, chunk lifecycle, multiplayer authority, duplicate-event and performance tests.

## 12. Validation status at audit time

- The integration base branch `gameplay/vfx-engine-integration` at `593a57de1a4180a53d8a204daa07c1891756da33` has a successful GitHub Actions build: run `51176949766`, build run `#199`.
- This verifies the inherited baseline only. It does not validate any new gameplay implementation or in-game behavior.
- Dedicated-server startup, multiplayer interaction, save/reload behavior and actual VFX appearance still require runtime testing.
- No gameplay-system code has been added in this architecture-only stage.
