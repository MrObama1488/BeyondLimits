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
4. Migrate the current showcase to the new timeline without changing its console UI. (Completed for particle playback.)
5. Add bounded camera feedback and cosmetic light contributions; optional post-processing remains planned.
6. Profile packet volume, client frame time and server tick time in client and dedicated-server runs.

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
- Server dispatch targets players within the showcase audience radius and rejects cross-dimension delivery.
- The client-only bridge is reached only after checking the physical distribution; the common network class does not import Minecraft client classes.
- The packet is one compact scene-start message. Particle positions and per-frame updates remain client-simulated.
- The Effect Console now emits one scene-start event using one of three profile-specific scene IDs; the old per-tick server particle emitter has been removed.
- Client setup registers all three timelines. A client tick adapter advances active scenes, and a deterministic particle layer renders charge, pulse, spiral, crown, core bloom, fireball, shockwave, dust wall, smoke column and mushroom-cap layers locally.
- LOW–ULTRA quality presets cap concurrent phase layers and a shared per-tick particle budget; every particle emission passes through the same limiter. The particle budget uses smoothed client render time to reduce submissions during sustained frame pressure and recover gradually.
- Camera feedback combines nearby scene impulses, interpolates between client ticks, applies distance attenuation, and clamps yaw, pitch and roll. It is cosmetic and limited to first-person view.
- Scene playback is cleared when the client world changes; distant particle layers and dimension mismatches are culled.

Cosmetic light contributions, optional post-processing and in-game visual profiling remain future work. Adaptive particle submission budgeting is implemented, while the current particle renderer remains an integrated particle-based pass rather than the final cinematic quality target.

## Automated asset pipeline (Blender-free)

Blender is not a required tool, build dependency, or user-facing step for Beyond Limits. The project must remain buildable and integratable without Blender being installed. Users are not expected to create, edit, export, or manually convert models.

Preferred production paths:
- Java 21 procedural geometry for runtime-generated shapes, animation, and deterministic scene structures.
- The approved VFX renderer and GLSL materials for GPU-side visual layers. Renderer ownership and shared rendering contracts remain with Central Development; VFX must consume the approved contract rather than introduce a second renderer or parallel shader lifecycle.
- PNG textures and procedural texture generation for masks, noise, and material inputs.
- Minecraft JSON models for simple block/item assets and resource definitions.
- Tripo-generated models as optional supplementary assets. Tripo is not a mandatory build dependency, and generated assets must be validated and converted automatically by the project pipeline before being committed or packaged.

Asset integration should be reproducible and automated: validate source format, normalize supported geometry/material data, place resources in canonical mod resource paths, and verify that the result loads in the target Minecraft/NeoForge version. If an asset cannot be processed automatically, it must not become a required manual step for the user or a hard build dependency. Prefer a procedural Java/GLSL replacement or defer the optional asset.

## Renderer implementation status and ownership

The current client implementation contains two complementary paths:
- `VfxClientParticleRenderer` provides the bounded cosmetic particle fallback and remains responsible for small-scale detail.
- `VfxGpuGeometryRenderer` submits direct line and additive surface geometry for selected scene phases. `VfxShaderRegistry` owns registration of the current glow shader.

This is an initial direct-geometry pass, not a volumetric renderer. The current filled geometry is limited to selected shells/ribbons; smoke columns, fire shells, and mushroom-cap mass are still primarily represented by particle layers. Do not describe these as volumetric or photorealistic until a true volume/mesh representation is implemented and visually validated in Minecraft.

Central Development owns shared renderer architecture, render-stage integration policy, shader lifecycle contracts, and any future GPU material/geometry API. VFX owns phase composition, temporal envelopes, procedural shape definitions, and effect-specific parameters within that approved contract. Changes to shared render infrastructure require coordination before implementation.

## Quality and validation gates

LOW, MEDIUM, HIGH, and ULTRA must scale optional detail and geometry complexity while preserving the primary effect silhouette. Adaptive particle submission budgeting is implemented; geometry complexity and shader cost still require explicit profiling and quality-tier controls as those systems expand.

Track validation separately:
1. Implemented in source.
2. Successfully built by CI.
3. Client and dedicated-server startup verified.
4. Effect visually inspected in Minecraft at each quality tier and accepted.

A successful build does not imply runtime compatibility or visual acceptance. No effect is considered visually complete solely because its Java sources compile.
