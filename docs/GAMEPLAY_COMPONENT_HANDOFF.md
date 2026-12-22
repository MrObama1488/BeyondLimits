# Gameplay Component Handoff — 3D Art / Gameplay

Status: proposed component ID contract for review; IDs below are not registered yet.

Target: Minecraft Java 1.21.1 / NeoForge 21.1.172 / Java 21.

## Current implemented contract

Gameplay now supports declarative machine layouts. A component rule can specify:
- exact/minimum/maximum block count;
- whether the block replaces casing or interior air;
- coordinate-aware placement: ANY, CASING, INTERIOR, CENTER, CORNERS, FLOOR, INNER_WALL or CEILING.

The validator is bounded to 16 × 16 × 16, checks loaded chunks before reading block state, reports component count/placement failures, and returns registry-ID component counts. A successful machine scan binds the controller Block Entity to the dimension, bounds, geometry profile and installed component counts. The binding is persisted in the controller NBT.

## Existing component

| Registry ID | Count | Placement | Owner |
|---|---:|---|---|
| `beyondlimits:effect_console` | exactly 1 | INTERIOR | Existing resource |

## Proposed next component IDs

These IDs and placements are proposals for 3D Art review, not registered gameplay dependencies yet.

| Proposed block/item ID | Count | Proposed placement | Gameplay purpose |
|---|---:|---|---|
| `beyondlimits:energy_core` | exactly 1 | CENTER | Main energy storage/generation module |
| `beyondlimits:stabilizer` | exactly 8 | CORNERS | Structural stabilization modules |
| `beyondlimits:energy_relay` | 2–4 | FLOOR | Energy distribution points |
| `beyondlimits:capacitor` | 2–4 | INNER_WALL | Auxiliary storage modules |

Gameplay will only register these after the IDs and model/resource ownership are reviewed, so the departments do not create conflicting block IDs.

## 3D Art deliverables after ID approval

For each approved block:
- blockstate JSON;
- block model JSON;
- item model JSON;
- texture PNG(s), with exact resource paths;
- loot table;
- crafting recipe (if intended to be craftable);
- English and Russian display names.

The model may be replaced or refined later without changing the Java registry ID or component-rule contract. No Blender dependency or user-operated asset processing is permitted.

## Integration contract

Gameplay owns Java registration, component counts, placement rules, structure compatibility and machine state. 3D Art owns the static model and texture resources. QA validates resource references and confirms the blocks load and render in Minecraft.

Please review the proposed IDs/counts before Gameplay adds their registrations to `ModBlocks` and `ModItems`.
