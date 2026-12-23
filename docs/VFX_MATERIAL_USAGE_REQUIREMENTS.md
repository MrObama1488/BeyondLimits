# VFX Engine 2.0 — Effect Material Usage Requirements

Status: VFX handoff to Central Development and 3D Art
Owner: VFX Department (effect semantics and animation requirements)
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21

## Purpose

This document maps the first cinematic event's visual layers to the neutral mask families already proposed by 3D Art and establishes the VFX-side sampling and animation requirements. It does not define Java renderer APIs, vertex layouts, shader registration, texture lifecycle, or GPU ownership. Central Development remains the authority for those interfaces.

The current color-only procedural surfaces remain the fallback. The textured soft-mask pass in the Central Development draft is a first material-path slice for core bloom; it is not yet a smoke or fire material system.

## Effect-to-mask mapping

| Effect layer | Primary map | Secondary map | Intended signal |
|---|---|---|---|
| Rising smoke column | cloud_density | smoke_erosion | Broad, soft density with broken, non-uniform edges |
| Mushroom crown / cap | cloud_density | smoke_erosion | Dense central billows, softer irregular perimeter |
| Shockwave leading rim | energy_rim | soft_disc | Narrow readable front with a broad low-intensity halo |
| Core bloom | soft_disc | energy_rim | Smooth radial falloff with a restrained bright boundary |
| Fireball shell | ember_mask | smoke_erosion | Uneven emissive breakup, avoiding a perfectly smooth sphere |
| Residual dust / ash | cloud_density | soft_disc | Soft low-contrast coverage; avoid hard circular sprites |

These are material roles, not a requirement to bind every map simultaneously. A profile should use only the maps needed for its active layers.

## Channel semantics

- cloud_density, smoke_erosion, and energy_rim are linear grayscale data maps with opaque alpha. RGB/luminance carries the signal; alpha must not be multiplied as a second copy of the same signal.
- soft_disc and ember_mask carry grayscale intensity plus matching alpha coverage. The shader must document whether it uses alpha alone or combines alpha and grayscale; applying the same falloff twice would make the layer excessively faint.
- Neutral masks contain no baked display color, bloom, exposure, or scene lighting. VFX supplies tint and time-dependent intensity.
- No mask should be treated as an emissive additive layer merely because it is used by a VFX effect. Smoke and diffuse cloud require a Central-approved translucent/coverage path; additive blending is reserved for explicitly emissive rims and energy.

## Animation requirements

- All UV motion is derived from the scene's fractional elapsed time and stable scene seed. Never reseed from the current tick or frame.
- Smoke density and erosion should drift at different low speeds and directions. The broad density field must remain the dominant silhouette; erosion only breaks up the boundary and internal detail.
- Crown UV motion must remain phase-locked to the shared smoke-plume timeline so the neck and cap do not visibly detach.
- Shockwave rim motion follows its expanding radius envelope. UV animation must not cause the ring to appear to travel independently of the shockwave front.
- Core bloom and fireball masks fade with their existing phase envelopes; texture animation must not outlive the owning phase.
- Resource reload, shader unavailability, or missing optional maps must preserve the existing color-only fallback.

## Quality profile intent

| Profile | Required behavior |
|---|---|
| LOW | Preserve the primary silhouette; one low-resolution map at most; no secondary erosion sampling |
| MEDIUM | Primary density or radial mask plus one restrained secondary detail map |
| HIGH | Full approved map pair with normal animation detail |
| ULTRA | Full approved maps and higher sampling/detail budget; do not reduce the main silhouette to save optional work |

Quality changes must not alter authoritative scene timing, dimensions of gameplay state, or deterministic phase progression. Central Development and QA own actual memory, sampler, and frame-time limits.

## Acceptance gates

1. Central Development confirms the runtime vertex/sampler contract, resource paths, color-space handling, blend equations, and reload lifecycle.
2. A diagnostic mask test proves UV orientation, linear grayscale sampling, alpha semantics, and filtering.
3. Smoke/cloud is tested with a non-additive coverage path; energy layers are tested separately with their approved emissive blend.
4. Resource reload and missing-resource fallback are verified.
5. LOW through ULTRA are profiled in the Minecraft client.
6. QA records in-game screenshots and visual acceptance separately from compilation and static PNG validation.

Until these gates pass, generated PNGs remain preview/source assets and must not be described as active runtime materials.
