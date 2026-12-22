# Beyond Limits — Automated Asset Production

Blender is not part of the required toolchain. Do not ask the user to install,
launch, or operate Blender, and do not make a build or asset-validation step depend
on a Blender-generated intermediate.

## Supported production paths

| Asset | Preferred source | Deliverable |
|---|---|---|
| Block and item geometry | Minecraft JSON | `models/block/*.json`, `models/item/*.json` |
| Block/item appearance | Authored or procedural PNG | `textures/block/*.png`, `textures/item/*.png` |
| VFX masks and noise | Deterministic procedural generation | PNG, after renderer contract approval |
| Dynamic clouds, smoke, fire, energy | Java 21 procedural geometry + GPU/GLSL | Runtime VFX renderer inputs |
| Optional complex mesh | Tripo 3D automated generation | Validated, licensed interchange asset and automated conversion |

## Automation requirements

- Generate deterministic assets from checked-in source or reproducible tool jobs.
- Keep generated outputs separate from source inputs.
- Validate all output bytes and metadata before integration.
- Record source, tool/version, parameters, license/provenance, hashes, and validation.
- Fail closed on missing textures, invalid geometry, unsupported formats, or unknown
  material semantics.
- Do not silently substitute placeholder assets for failed production outputs.
- No user-operated editor, manual cleanup, or Blender export step.

## Tripo 3D boundary

Tripo is optional, not a mandatory dependency. Use it only when a mesh materially
benefits from generated 3D geometry and an approved automated integration path exists.
Provider credentials must remain outside source control and chat. Paid generation
requires explicit authorization and a spend ceiling. Generated output must be
inspected and validated before it is admitted to the repository.

## VFX ownership

Dynamic volumetric-looking clouds, smoke, fire, shockwaves, and energy shells should
be implemented as deterministic Java 21 geometry/particle systems and GPU/GLSL
effects under the VFX runtime owner. 3D Art supplies art direction, reference
silhouettes, static model resources, and texture sources where the shader contract
supports them; it must not create a parallel runtime renderer.

## Acceptance

A resource is not complete merely because its source file exists or JSON compiles.
Require static validation, build/integration validation, and in-game visual review.
Report each gate separately.

## Resource validation

Run the repository validator from any working directory:

\`\`\`bash
python tools/procedural-assets/validate_resources.py
\`\`\`

The standard-library-only validator checks model/blockstate JSON, in-namespace
model and texture references, parent models, element bounds, face UV values,
PNG headers, dimensions, and IHDR CRC. It does not replace Minecraft client
loading or in-game visual acceptance.


## Procedural VFX mask previews

Generate a deterministic, dependency-free preview set:

\`\`\`bash
python tools/procedural-assets/generate_vfx_masks.py
\`\`\`

Optional controls: \`--size 128|256|512|1024\`, \`--seed INTEGER\`, and
\`--output PATH\`. The generator creates cloud density, smoke erosion, energy
rim, soft disc, and ember masks plus a manifest describing their channel
semantics. The default destination is \`tools/procedural-assets/preview-output/\`.

**Important:** these are preview/source outputs, not Minecraft runtime assets.
The current VFX shader uses POSITION_COLOR, declares no samplers, and has no UV
vertex attribute. Do not copy these PNGs into \`src/main/resources\` or claim
they are rendered until Central Development approves and implements the
texture/material input contract.

## Procedural mask regression tests

Run the dependency-free regression tests:
```bash
python tools/procedural-assets/test_vfx_masks.py
```

The tests validate RGBA8 PNG structure and chunk CRCs, grayscale channel consistency,
opaque-alpha semantics for density/erosion/rim maps, deterministic output for a
fixed seed, seed variation, and soft-map alpha coverage. Temporary outputs are
created outside the repository runtime-resource tree.

## Procedural mask quality analysis

After generating previews, run:
```bash
python tools/procedural-assets/analyze_vfx_masks.py
```

The analyzer reports luminance mean/deviation, occupied tonal bins, alpha coverage,
and mean neighboring-pixel delta. It rejects missing maps, near-uniform fields,
insufficient tonal spread, and alpha semantics that contradict the map type.
These numeric checks cannot judge cloud silhouette, naturalness, perceptual banding,
temporal animation, or in-game appearance.

## Animated VFX flipbook previews

Generate cyclic preview sequences for smoke density, cloud density and the energy rim:

```bash
python tools/procedural-assets/generate_vfx_flipbooks.py --size 256 --frames 24 --fps 12
```

The tool writes numbered RGBA8 PNG frames and a `manifest.json` into
`tools/procedural-assets/animated-preview/` by default. Cloud and smoke use
coherent periodic UV advection rather than per-frame random reseeding; the energy
rim uses a restrained cyclic intensity pulse. The manifest includes a numeric
last-to-first frame delta for review.

These are offline flipbook previews, not runtime assets. The current Central
Development shader has no samplers or UV attributes, so Minecraft cannot consume
these sequences yet. Keep generated files out of `src/main/resources` until
Central Development approves and implements the texture contract.

## Flipbook temporal regression analysis

After generating animated previews, run:
```bash
python tools/procedural-assets/analyze_vfx_flipbooks.py
python tools/procedural-assets/test_vfx_flipbooks.py
```

The analyzer checks frame dimensions, numbering, grayscale integrity, adjacent
frame deltas, unusually large temporal transitions, and the last-to-first loop
seam. It reports PASS/WARN/FAIL. These numeric checks do not replace playback
review: they cannot reliably identify perceptual flicker, unnatural motion,
silhouette quality, or visual defects in Minecraft.

## Layered cloud-volume previews

Generate a cyclic RGBA flipbook with independent density scales:
```bash
python tools/procedural-assets/generate_cloud_layers.py --size 256 --frames 24 --fps 12
python tools/procedural-assets/test_cloud_layers.py
```

The channels separate broad cloud mass (R), travelling folds (G), fine turbulence
(B), and erosion detail (A). Low-frequency domain warping bends the broad field;
medium and fine scales move at distinct integer phase frequencies so the cycle
closes deterministically. This is a layered 2D density-field authoring aid, not
true volumetric rendering. Outputs stay under
`tools/procedural-assets/cloud-layer-preview/` and must not enter runtime
resources until Central Development approves a UV/sampler/material contract.

## Stylized cloud silhouette previews

Generate a cyclic cloud crown/neck silhouette for visual composition review:
```bash
python tools/procedural-assets/generate_cloud_silhouette.py --size 256 --frames 24 --fps 12
python tools/procedural-assets/test_cloud_silhouette.py
```

RGBA separates interior density, broad billow structure, fine edge breakup, and
outer coverage. The silhouette uses a soft joined crown/neck form with deterministic
noise deformation and a periodic phase. This is an artistic 2D mask, not a physical
simulation or a volumetric renderer. Outputs remain in
`tools/procedural-assets/cloud-silhouette-preview/` until the approved runtime
texture contract is implemented.


## 2.5D layered parallax cloud previews

Generate three independent atmospheric-cloud depth planes:
```bash
python tools/procedural-assets/generate_cloud_parallax.py --size 256 --frames 24 --fps 12
python tools/procedural-assets/test_cloud_parallax.py
```

The generator writes separate background, midground, and foreground RGBA8
flipbooks plus a manifest containing depth order, scale, density, parallax
amplitude, channel semantics, frame hashes, and loop-seam metrics. Each layer
uses neutral grayscale RGB density and independently declared alpha coverage.
All planes share a deterministic periodic phase while using different drift
harmonics and spatial scales. Render order is far-to-near.

This is a 2.5D layered art preview, not a volumetric renderer or physical
simulation. It remains outside runtime resources: the Central v1 contract
defines a one-texture Sampler0 material input, but the translucent smoke/cloud
render path, runtime material registration, resource reload, and in-game visual
acceptance still require Central Development and QA validation.
