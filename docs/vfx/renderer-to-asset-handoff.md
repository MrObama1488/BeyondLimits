# VFX Engine 2.0 — Renderer-to-Asset Handoff

Status: 3D Art compatibility audit; proposed contract, not an approved runtime API.
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.

## Audited renderer surface

Audited against the `vfx/engine-architecture` branch at commit
`73a314fc524a99c2d1ec15d1b8b6989217e2037f`.

The current GPU geometry pass exposes the following asset-facing facts:

- The active custom render types use `DefaultVertexFormat.POSITION_COLOR`.
- The glow shader declares only `Position` and `Color` attributes.
- The shader JSON declares no texture samplers.
- The fragment shader derives its output from vertex color; it does not sample masks,
  noise, sprites, normal maps, or material textures.
- Geometry is currently submitted as line segments and colored quads/ribbons.
- The existing pass is additive and depth-tested. It is not a general translucent
  material pipeline and does not currently expose a reusable textured-mesh contract.

Relevant implementation:
- `VfxGpuGeometryRenderer`
- `VfxShaderRegistry`
- `assets/beyondlimits/shaders/core/vfx_glow.json`
- `assets/beyondlimits/shaders/core/vfx_glow.vsh`
- `assets/beyondlimits/shaders/core/vfx_glow.fsh`

## Consequence for 3D Art

A PNG mask library can be authored now as source material, but it cannot be consumed
by the current glow pass without a Central Development change: there are no UV
attributes, sampler declarations, or texture bindings in this pass.

To avoid shipping decorative assets that are never sampled, the first production
texture set is gated on an explicit Central Development decision about the material
input path. The current line/ribbon geometry can continue to use vertex color without
any texture dependency.

## Contract decisions requested from Central Development

Please confirm or amend these points before the first runtime-bound texture package:

1. **Vertex layout:** retain `POSITION_COLOR` for untextured primitives, or add a
   separate textured format with position, color, UV, and any required normal/tangent
   data. Prefer a separate render type rather than silently changing the existing one.
2. **Texture sampling:** exact resource-location convention and binding/sampler names.
3. **Color space:** whether mask channels are sampled as linear data; whether any
   authored color textures are sRGB.
4. **Alpha:** define whether alpha means opacity, density, emission mask, or is unused.
   These meanings must not be overloaded between materials.
5. **Filtering and mipmaps:** required min/mag filters, mipmap policy, and wrap mode.
6. **Texture formats:** confirm RGBA8 support and whether single-channel formats are
   available or whether grayscale values should be replicated into RGB.
7. **Coordinates:** UV origin/orientation, tiling convention, and whether noise is
   sampled in object, world, or normalized local coordinates.
8. **Quality tiers:** texture resolution and optional-map policy for LOW, MEDIUM,
   HIGH, and ULTRA.

## Proposed neutral asset semantics (pending approval)

Once the sampling contract is approved, 3D Art proposes separate, un-packed maps:

| Asset family | RGB meaning | Alpha meaning | Sampling intent |
|---|---|---|---|
| Cloud density | grayscale density | unused unless explicitly approved | seamless tiled noise |
| Erosion detail | grayscale breakup | unused unless explicitly approved | seamless tiled noise |
| Soft disc | neutral white mask | radial opacity | clamp-to-edge sprite |
| Energy rim | neutral white rim mask | radial opacity | clamp-to-edge sprite |

These are proposals, not claims about the current shader. No channel packing will be
used until each channel's meaning and color-space treatment are approved.

## 3D Art implementation gate

After written confirmation:
- produce compact 128×128 seamless cloud and erosion masks;
- produce 128×128 soft-disc and energy-rim sprites;
- validate PNG dimensions, color mode, alpha ranges, and edge continuity;
- include preview/contact-sheet references and document memory cost;
- keep all texture assets independent of scene timing and gameplay;
- do not change shader registration, render types, Java APIs, or network payloads.

Until then, 3D Art will focus on renderer-compatible untextured geometry references
and resource documentation. In-engine visual acceptance remains mandatory after
the renderer consumes the assets.
