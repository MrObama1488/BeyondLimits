# Blender VFX silhouette source

Run from the repository root with Blender 4.x:

```bash
blender --background --python tools/blender/generate_vfx_cloud_forms.py
```

The script generates two art-source GLB meshes under `build/vfx/`:
- `cloud_crown.glb` — broad irregular crown with a broken underside roll.
- `smoke_column.glb` — tapered rising column with softly joined shoulders.

The forms use seeded procedural metaball geometry, so their silhouettes are stable
between runs. UVs are generated as a future material-authoring starting point.

**Important integration boundary:** these GLBs are not loaded by Minecraft and are
not claimed to be runtime-ready. The current VFX glow pass consumes position/color
geometry only and has no mesh importer or texture sampler. Conversion to the runtime
format must wait for Central Development's approved mesh/material contract.

Visual acceptance requires opening the generated GLBs in Blender, inspecting
silhouette continuity and normals, then testing the eventual runtime implementation
in Minecraft. This script has not been executed in Blender in this commit.
