# VFX Engine 2.0 — Textured Material Contract Proposal

Status: PROPOSAL — requires Central Development approval before runtime implementation.
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.
Owner: 3D Art (asset semantics); Central Development (runtime API, GPU layout, shader and resource lifecycle).

## 1. Current compatibility boundary

The audited Central Development HEAD at this revision is `47b18c6f9e3a75f82a6e68dca23ed54e750bb1e3` (`Add broad travelling folds and a curled crown rim`).
The latest Central Development change adds broad travelling folds and a curled crown rim to procedural geometry. The glow shader contract remains untextured: no samplers and only Position/Color attributes. Flipbook previews therefore remain offline art-review assets; runtime animation requires an approved UV/sampler/material path.

Therefore this document does not claim that existing PNG previews are runtime-consumable. No Java or GLSL changes are proposed in the 3D Art branch.

## 2. Proposed first implementation

Add a separate textured surface render type rather than changing the existing glow line/surface types in place.

- Vertex format: `POSITION_COLOR_TEX` (Position, Color, UV0).
- Preserve the current untextured POSITION_COLOR passes as a fallback and for geometry that does not need maps.
- Initial sampler: `Sampler0`, bound through the render type's texture state to one resource location per material draw.
- UV origin/orientation must be explicitly tested against Minecraft's vertex convention; UV values are normalized 0..1. No assumption of atlas packing in the first version.
- Use individual PNG resources first. Atlas support can be a later optimization once reload and UV contracts are stable.

Central Development must confirm the exact RenderType/shader registration implementation for the target NeoForge version before adopting this proposal.

## 3. Texture payload semantics

Initial source format: PNG, 8-bit RGBA.

| Map family | RGB meaning | Alpha meaning | Color space |
|---|---|---|---|
| Cloud density | Neutral grayscale density | Opaque (255) | Linear data |
| Smoke erosion | Neutral grayscale erosion field | Opaque (255) | Linear data |
| Energy rim | Neutral grayscale rim intensity | Opaque (255) | Linear data |
| Soft disc | Neutral grayscale falloff | Opacity/intensity | Linear data |
| Ember mask | Neutral grayscale breakup/intensity | Opacity/intensity | Linear data |

These are data masks, not authored display-color textures. They must be sampled as linear data; do not apply sRGB decoding to mask channels. If colored albedo/emissive artwork is introduced later, its color-space treatment must be specified separately.

## 4. Sampling and compositing defaults (proposal)

- Filtering: linear for soft cloud, smoke, and glow masks.
- Wrap: clamp-to-edge for radial/disc masks; repeat only for explicitly tileable materials.
- Mipmaps: enabled only where the resource and runtime upload path support them; validate that thin rims and soft alpha do not disappear at distance.
- Alpha: masks with opaque alpha use RGB/luminance as the signal. Soft-disc and ember maps use alpha as an additional coverage/intensity signal; avoid multiplying the same falloff twice without a documented material equation.
- Blend: additive for emissive energy layers; alpha/additive policy for smoke/cloud layers must be chosen by Central Development per pass. Do not treat all masks as additive by default.
- Depth test/write, culling, and sorting remain render-pass decisions owned by Central Development.

## 5. Resource and reload contract

Proposed resource root:
`assets/beyondlimits/textures/vfx/masks/<name>_<resolution>.png`

The renderer must resolve resources through Minecraft's resource system and survive resource reloads. Texture objects must not be cached across reload without invalidation. Missing textures or shader compilation failure must fall back to the existing untextured pass rather than crash the client.

The asset manifest should record: map id, dimensions, format, channel semantics, color space, intended wrap/filter, seed/provenance, and whether the file is preview-only or runtime-approved.

## 6. Quality tiers

Suggested defaults, subject to GPU memory/performance profiling:

| Profile | Mask resolution | Optional map policy |
|---|---:|---|
| LOW | 64 | One primary mask; skip secondary detail |
| MEDIUM | 128 | Primary plus one secondary mask |
| HIGH | 256 | Full approved mask set |
| ULTRA | 512 | Full set; higher sampling/detail budget |

Quality selection must not change deterministic scene timing or authoritative gameplay state. Runtime memory budgets and actual texture binding counts require Central Development approval.

## 7. Acceptance gates before runtime assets ship

1. Central Development approves vertex format, sampler name, resource path, and binding lifecycle.
2. A minimal textured quad test renders a known checker/mask with correct UV orientation.
3. Resource reload and missing-resource fallback are tested.
4. Linear mask values and alpha behavior are verified with a diagnostic grayscale ramp and soft-disc test.
5. LOW/MEDIUM/HIGH/ULTRA budgets are profiled on representative hardware.
6. QA verifies client stability and Minecraft in-game appearance.

Until these gates pass, files produced by `generate_vfx_masks.py` remain standalone previews under `tools/procedural-assets/preview-output/` and must not be copied into runtime resources or described as integrated materials.

## 8. Department handoff

- **Central Development:** review/accept or revise the proposed GPU and resource contract; implement the runtime texture path.
- **3D Art:** maintain source masks, semantics, manifests, and static validation; package runtime textures only after approval.
- **VFX:** identify which phases need density, erosion, rim, or soft-disc inputs and specify the desired compositing behavior.
- **QA:** verify reload safety, fallback, performance tiers, and visual output in-game.
