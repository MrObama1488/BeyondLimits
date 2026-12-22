# VFX ENGINE 2.0 — 3D Art Resource Pipeline
Status: proposal for Central Development review
Owner: 3D Art Department
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21

## Scope
This document defines the asset-side deliverables for the shared VFX renderer. It does not define or modify Java APIs, render passes, shader registration, network payloads, or gameplay behavior. Central Development owns those interfaces; VFX Department owns effect composition and timelines.

## Current asset baseline
The 3D Art branch currently contains:
- Reinforced Casing: custom block texture and 10-element block model.
- Effect Console: Subtle, Standard, and Cinematic models with dedicated material textures.
- Surveyor: handheld model, body/front/optic textures, 15 geometry elements, and a UV refinement pass.

The branch has no dedicated `textures/vfx` package, no shader source assets, and no reusable cloud/energy-shell geometry package at this audit point.

## Proposed resource layout
Subject to Central Development approval:
- `assets/beyondlimits/textures/vfx/noise/` — seamless grayscale noise and erosion masks.
- `assets/beyondlimits/textures/vfx/sprites/` — soft discs, rings, streaks, ember masks.
- `assets/beyondlimits/models/vfx/` — static reusable meshes only when GPU procedural geometry is insufficient.
- `docs/vfx/assets/` — source notes, channel packing, dimensions, and preview references.

## Texture contract proposal
For shader-sampled masks:
- Prefer power-of-two dimensions (128, 256, 512) and seamless edges for tiled noise.
- Use RGBA8 unless the renderer explicitly requests another format.
- Grayscale masks should replicate the scalar into RGB; alpha should be documented separately rather than assumed.
- Keep masks neutral (white/gray); tint and intensity belong to the material/shader.
- Avoid baking bloom, exposure, or scene lighting into reusable masks.
- Document whether a texture is tileable, its intended filtering, and whether mipmaps are desirable.
- Use separate maps when channel semantics differ; channel packing requires a written contract from Central Development.

## Reusable asset families
1. Cloud density: low/mid-frequency seamless noise plus erosion detail.
2. Soft sprite: radial alpha mask for generic glow, dust, and soft light cards.
3. Energy boundary: neutral ring/rim mask; renderer supplies color and animation.
4. Surface breakup: high-frequency erosion/noise for animated material distortion.
5. Mesh silhouettes: generic shells and billows only where the agreed renderer consumes explicit geometry.

## Quality gates
Every asset submission must include:
- Valid PNG/JSON parsing and exact resource path checks.
- Declared dimensions, color mode, alpha semantics, and intended sampling.
- UV bounds and geometry bounds checks for models.
- No accidental external texture references or missing assets.
- At least one in-engine screenshot before visual acceptance. A parsed model or valid PNG alone is not visual approval.
- Performance classification (texture memory, mesh complexity, expected layer count) agreed with VFX/QA.

## Profile intent
The asset package must not force ULTRA resources on LOW/MEDIUM devices. Supply scalable variants or mip/LOD-friendly resources where the renderer requires them. Profile selection and runtime budgets remain owned by Central Development and QA.

## Department boundaries
- 3D Art: geometry, texture authoring, material source maps, resource documentation.
- VFX: effect timelines, layer composition, animation envelopes, effect-specific parameterization.
- Central Development: shader/render architecture, GPU buffers, material API, resource loading, quality-profile integration.
- Gameplay: event triggers and synchronization.
- QA: correctness, frame-time, memory, compatibility, and artifact validation.

## Immediate next work
1. Agree on the shader material input contract with Central Development.
2. Produce a small reusable texture set and document its channel semantics.
3. Create generic cloud/energy silhouettes only after the renderer's geometry input format is agreed.
4. Validate the first asset set in the actual Minecraft client before declaring visual acceptance.
