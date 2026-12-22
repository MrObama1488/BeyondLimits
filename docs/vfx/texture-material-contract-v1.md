# VFX Engine 2.0 — Texture and Material Contract v1

Status: Central Development interface decision
Target: Minecraft Java 1.21.1 / NeoForge 21.1.172 / Java 21
Scope: Client-only cosmetic rendering. This document does not claim that textured VFX rendering is already implemented.

## 1. Current renderer boundary

The current glow pass uses `POSITION_COLOR`, `NO_TEXTURE`, and additive blending. It can render procedural colored lines and surfaces, but it has no UV input or texture sampler. Procedural PNG previews are therefore source assets only; they are not active runtime materials yet.

The existing color-only glow pass remains supported as the fallback path. Textured materials must be introduced as a separate optional pass rather than changing the vertex contract underneath existing geometry.

## 2. Canonical resource layout

Runtime-bound VFX textures use the mod namespace:

- `assets/beyondlimits/textures/vfx/noise/`
- `assets/beyondlimits/textures/vfx/masks/`
- `assets/beyondlimits/textures/vfx/sprites/`

Use lowercase snake_case names. Every texture must have a manifest entry documenting its purpose, dimensions, channel semantics, color-space intent, alpha meaning, filtering, wrap behavior, quality tier, source generator/version, deterministic seed where applicable, and SHA-256.

No external file path, remote URL, or editor-generated intermediate may be required at runtime.

## 3. Material input contract

The textured pass is separate from the existing `POSITION_COLOR` pass.

Required vertex inputs:
- position in the established world/camera-relative convention;
- UV0;
- vertex RGBA tint.

Required shader sampler:
- `Sampler0`, bound to the material's declared texture resource.

The initial material interface is deliberately narrow: one RGBA texture plus vertex tint and scalar uniforms supplied by the owning render pass. Do not invent extra samplers or a competing material registry without a follow-up Central decision.

A material preset must declare:
- stable material ID;
- texture resource location;
- blend mode (additive or translucent);
- depth-test and depth-write policy;
- UV tiling policy;
- scalar intensity and opacity ranges;
- quality tier and whether it is optional;
- fallback behavior when shader or texture loading fails.

## 4. Texture semantics

Use PNG RGBA8 for the first supported asset tier to maximize compatibility with the current resource pipeline.

Each map must declare one semantic class:

- **Color/emission:** RGB contains authored color or emission tint. Treat as color data.
- **Density/erosion/noise:** RGB channels carry scalar data; document which channel is authoritative. Treat as data, not display color.
- **Opacity:** alpha carries coverage only when explicitly declared.
- **Sprite mask:** alpha carries coverage; RGB should remain neutral unless the material explicitly consumes RGB.

Do not infer channel meaning from the filename. Do not pack unrelated signals into channels until a shader contract explicitly documents that packing.

For data maps, avoid color grading or baked lighting. For all assets, avoid baking bloom, exposure, or camera effects into the texture.

## 5. Sampling and animation rules

- UV animation must be deterministic from scene seed and scene time.
- Do not generate new random UV offsets every frame.
- Tiled textures must have validated seamless edges.
- Non-tiled masks must declare clamp behavior.
- Mipmap and filtering choices must be recorded per material; do not assume one setting suits every mask.
- Geometry and texture coordinates must remain stable under partial-tick interpolation.
- Resource reload must safely replace texture/shader references without retaining stale GPU objects.

## 6. Blend and depth rules

- Additive materials are for emissive energy accents and must preserve useful depth ordering.
- Translucent materials are for smoke/diffuse masks and must define a deterministic sorting strategy or use a bounded order-independent approximation.
- Do not use additive blending as a universal substitute for smoke transparency.
- Depth writes remain disabled for translucent overlays unless a specific pass proves that writing depth is required.
- Every pass must restore or isolate render state through the normal Minecraft render-type lifecycle.

## 7. Quality and performance

LOW/MEDIUM/HIGH/ULTRA may vary texture resolution, optional maps, geometry density, and secondary layers. The primary silhouette must remain readable at every tier.

- LOW: one low-resolution map, minimal geometry, no optional distortion.
- MEDIUM: standard map resolution and limited secondary detail.
- HIGH: full supported material detail and coherent UV animation.
- ULTRA: highest supported source resolution and optional material layers.

Use bounded texture memory and explicit per-scene budgets. Optional texture reads and secondary maps must be the first features removed under frame pressure.

## 8. Required validation gates

Before a PNG becomes a runtime resource:
1. Validate PNG signature, IHDR CRC, dimensions, bit depth, color type, and alpha range.
2. Validate manifest completeness and resource-location case.
3. Validate seamless edges when the map is marked tileable.
4. Validate that the selected shader declares the expected sampler and vertex inputs.
5. Validate that the resource loads after a client resource reload.
6. Verify actual in-game appearance and frame-time impact on LOW/MEDIUM/HIGH/ULTRA.

Static validation and a successful Gradle build do not constitute visual acceptance.

## 9. Ownership

- **Central Development:** shader registration, vertex formats, texture binding, render types, resource lifecycle, material interface, and integration.
- **3D Art:** PNG sources, manifests, provenance, static model assets, and texture validation.
- **VFX:** effect-specific material choices, UV animation envelopes, composition, and visual acceptance references.
- **Gameplay:** no renderer or texture ownership; it only triggers canonical scene events.
- **QA:** resource reload, missing-texture fallback, render-state, memory, frame-time, and profile validation.

## 10. Migration sequence

1. Preserve the existing color-only glow pass as a fallback.
2. Add a dedicated textured vertex/shader/render-type path.
3. Add a small material registry with explicit resource and blend declarations.
4. Integrate one neutral soft-mask test material before smoke or cloud assets.
5. Verify reload, fallback, sorting, and all quality tiers in Minecraft.
6. Only then admit the procedural cloud/smoke/energy PNG set as active runtime resources.

Until steps 2–5 are implemented and runtime-tested, procedural PNGs remain previews/source assets and must not be described as rendered VFX materials.
