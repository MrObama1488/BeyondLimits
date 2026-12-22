# Beyond Limits — VFX Engine 2.0 Architecture

Target: Minecraft Java 1.21.1, NeoForge 21.1.172, Java 21.

## Goals
- Keep gameplay authority and world validation on the logical server.
- Move cosmetic simulation and rendering to clients.
- Make scene timing deterministic and phase-driven.
- Make quality presets control visual budgets rather than gameplay.
- Preserve the existing Effect Console entry point during migration.

## Runtime boundaries

### Server authority
The server validates the trigger, dimension, origin, range and audience. It creates a scene-start event containing a scene identifier, origin, seed, start game time, and compact parameters. It does not stream individual particle coordinates.

### Client simulation
Clients receive the scene event and simulate cosmetic layers locally from the seed and elapsed time. The same seed and scene time must produce the same result. Client-only classes must never be referenced from common/server-loaded classes.

### Rendering
The renderer owns camera feedback, cosmetic light contributions, shader/post-processing integration and particle emission. Rendering must be optional and degrade gracefully when graphics features are unavailable.

## Timeline model
VfxPhase describes a named interval. VfxTimeline is immutable and supports overlapping phases, required for layered charge, pulse, column and cloud sequences.
Scene time uses ticks. Render interpolation uses partial tick on the client and must not mutate authoritative scene time.

## Quality model
VfxQuality provides LOW, MEDIUM, HIGH and ULTRA visual budgets. The client may reduce the effective budget dynamically. Quality must never change gameplay outcomes or server validation.

## Migration plan
1. Introduce pure timeline and quality primitives.
2. Add a scene definition and client-side scene runner.
3. Add a compact server-to-client scene-start packet and audience tracking.
4. Migrate the current showcase to the new timeline without changing its console UI.
5. Add custom particle rendering, camera feedback and optional post-processing.
6. Profile packet volume, client frame time and server tick time.

## Constraints
- Do not register client renderers from common code.
- Do not send one network packet per particle.
- Bound active scenes and per-frame particle budgets.
- Stop scenes when their audience is gone or their origin becomes invalid.
- Avoid global mutable scene collections without lifecycle ownership.
- No changes to other departments' files without coordination.


## Implemented NeoForge networking boundary

The current transport adapter uses NeoForge 1.21.1 custom play payloads:
- `VfxSceneStartPayload` carries scene ID, dimension ID, origin, deterministic seed and server start tick.
- `VfxNetwork` registers it with `RegisterPayloadHandlersEvent` using `playToClient`.
- Server dispatch targets a selected player and rejects cross-dimension delivery.
- The client-only bridge is reached only after checking the physical distribution; the common network class does not import Minecraft client classes.
- The packet is one compact scene-start message. Particle positions and per-frame updates remain client-simulated.

The client runtime now registers a built-in `showcase` timeline during client setup. A client tick adapter advances active scenes, and a deterministic particle layer renders the `charge`, `pulse`, `spiral` and `crown` phases locally. LOW–ULTRA quality presets also cap concurrent phase layers and particle density. The scene-start transport is ready, but the existing Effect Console has not yet been switched to emit the new `showcase` event; until that migration is completed, the new renderer remains dormant and the legacy showcase remains in use.
