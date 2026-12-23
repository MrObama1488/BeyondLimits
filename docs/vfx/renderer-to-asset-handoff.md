# VFX Engine 2.0 — Renderer-to-Asset Handoff

Status: current 3D Art compatibility audit; runtime texture/mesh contract remains unapproved.
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.
Audited Central Development branch: `vfx/engine-architecture` at
`1b54986320aca75777fea23506f34ffd65dd67f5`.

## Production rule: no Blender dependency

Blender is not a required tool, build dependency, validation step, or user action.
The user will not install or operate Blender and will not manually process assets.
3D Art must deliver resources in directly consumable formats, or provide
reproducible automated processing that runs in the project's supported toolchain.

Preferred production technologies:
- Java 21 procedural geometry and deterministic animation.
- GPU / GLSL for materials, lighting, glow, and compositing.
- PNG for authored or procedurally generated masks and texture maps.
- Minecraft block/item JSON for static block and item geometry.
- Tripo 3D as an optional automated source of additional meshes, subject to
  account availability, licensing, validation, and explicit spend approval.

Tripo output is not automatically game-ready. Any selected asset must pass
automated format, topology, scale, material, texture, license, and runtime checks.
No Blender conversion or manual cleanup may be required as a hidden prerequisite.

## Audited renderer surface

The current `VfxGpuGeometryRenderer` still declares both custom passes with
`DefaultVertexFormat.POSITION_COLOR`. The glow shader consumes position and color,
the render types use `NO_TEXTURE`, and the submitted geometry is lines and colored
quads/ribbons. The pass is additive and depth-tested.

The current pass therefore supports renderer-compatible procedural geometry with
vertex colors, but it does not yet expose a general textured mesh/material importer.
The recent mushroom-crown dome refinement changes geometry composition, not the
asset input contract.

Relevant implementation:
- `VfxGpuGeometryRenderer`
- `VfxShaderRegistry`
- `assets/beyondlimits/shaders/core/vfx_glow.json`
- `assets/beyondlimits/shaders/core/vfx_glow.vsh`
- `assets/beyondlimits/shaders/core/vfx_glow.fsh`

## 3D Art ownership boundary

3D Art owns:
- Minecraft JSON block/item models and their PNG textures.
- PNG masks and texture sources with documented dimensions, channels, color space,
  alpha semantics, and filtering expectations.
- Asset manifests, provenance, licenses, and automated static validation.
- Art direction and visual acceptance criteria for geometry/materials.

Central Development owns:
- Runtime mesh/material import APIs and GPU vertex layouts.
- Shader registration, texture binding, resource lifecycle, and render-state safety.
- Optional automated Tripo integration and conversion pipeline architecture.

VFX owns effect composition, animation, timing, and procedural cloud/smoke/fire
geometry where it belongs in the runtime effect renderer. 3D Art supplies visual
references, texture sources, and model resources without duplicating VFX runtime code.

## Texture contract gate

Before producing runtime-bound texture packages, Central Development must confirm:
1. Vertex layout and whether a separate textured render type will be added.
2. Texture resource-location convention and exact sampler names.
3. Linear-data versus sRGB treatment.
4. Alpha semantics per map (opacity, density, emission, or unused).
5. Filtering, mipmaps, and wrap mode.
6. Supported texture formats.
7. UV orientation, tiling, and coordinate space.
8. LOW / MEDIUM / HIGH / ULTRA resolution and optional-map budgets.

Until that decision is recorded, 3D Art may prepare source specifications and
standalone previews, but must not claim PNG masks are consumed by the current
runtime shader or ship them as active runtime materials.

## Automated quality gates

Every committed asset must have machine-checkable validation where applicable:
- JSON parses and model/blockstate references resolve.
- PNG dimensions, bit depth, color mode, alpha ranges, and edge continuity validate.
- Model coordinates and element bounds are within Minecraft's expected range.
- Resource paths and namespace references are case-correct.
- Asset provenance and license are recorded.
- No build, test, or runtime path invokes Blender or expects a manually generated file.

Minecraft in-game visual acceptance remains a separate required gate. Static
validation and successful compilation do not prove visual quality.
