# Resource Pipeline Audit — Core Integration

**Branch:** `central/core-integration`  
**Audited revision:** `9063e35bd5d4d0de3e28e5af6f88d9d6532daea0`  
**Scope:** resource layout, model texture references, mod bootstrap, and the current PNG validator integration boundary.

## Findings

### 1. No project-owned PNG textures are present

The complete recursive tree under `src/main/resources/assets/beyondlimits` contains blockstates, language files, and block/item model JSON files. It contains no `textures/` directory and no PNG blobs.

The current block models therefore use vanilla texture identifiers, for example:

- `minecraft:block/iron_block`
- `minecraft:block/polished_deepslate`
- `minecraft:block/deepslate_tiles`
- `minecraft:block/sea_lantern`
- `minecraft:block/blackstone`

This is a valid temporary fallback, but it is not yet a project-owned material/texture pipeline and does not provide custom metal, emissive masks, roughness data, or other authored VFX materials.

### 2. Resource loading is currently delegated to Minecraft/NeoForge

The mod bootstrap registers blocks, items, creative tabs, and menus through deferred registers. No custom resource manager listener, texture upload path, shader registration, or asset discovery service is currently present in the audited source tree.

This is appropriate for the current vanilla JSON model resources. Core must not introduce a parallel texture loader merely to consume the PNG validator.

### 3. PNG validation is not currently wired to assets

`PngAssetValidator` is a standalone bounded PNG-container/IDAT validator. Since the repository currently has no project-owned PNG assets and no custom asset ingestion path, there is no truthful runtime call site to connect it to yet.

The validator's guarantees remain limited to the supported non-interlaced RGBA8 PNG structure and zlib scanline stream. It does not inspect the visual meaning of alpha values, prove texture suitability, or verify in-game rendering.

### 4. Model variants exist, but are not a material pipeline

The effect console blockstate selects subtle, standard, and cinematic model JSON variants through its `profile` property. Those models still reference vanilla textures. The variants should not be described as shader/material quality tiers until the VFX renderer actually consumes corresponding material definitions.

## Core integration decision

Do **not** add a runtime resource reload listener or a custom texture loader at this stage. That would create an unused integration layer and risk competing with Minecraft's resource manager and the VFX department's renderer.

Keep `PngAssetValidator` as a reusable validation primitive. When the VFX/Art departments add authored PNG assets or define an ingestion manifest, Core can add a bounded build-time validation task or a narrowly scoped resource-reload validation adapter at the agreed ownership boundary.

## Integration gate for the first authored texture batch

Before wiring validation into a pipeline, require:

1. A committed asset inventory with canonical `beyondlimits:` resource keys and exact resource paths.
2. Agreed PNG constraints per asset class (dimensions, RGBA8 requirement, alpha semantics, and size budget).
3. Confirmation from VFX/Art whether assets are ordinary Minecraft textures, shader inputs, masks, or generated runtime textures.
4. A clear owner for the manifest and reload lifecycle.
5. Tests proving missing, malformed, oversized, and valid assets are handled without crashing dedicated servers or blocking client resource reloads.

## Ownership and non-goals

- Core owns validation primitives, resource-key safety, integration contracts, and build-time checks.
- VFX owns shader/material consumption and rendering behavior.
- Art owns authored visual content and its asset metadata.
- Gameplay must not depend on texture paths or client rendering classes.
- This audit does not modify any Gameplay- or VFX-owned implementation files.

## Status

**Audit complete; runtime integration intentionally deferred.** The current repository has no custom PNG asset to validate and no custom asset-loading path to hook. Revisit this decision when the first project-owned texture batch or VFX material manifest is committed.
