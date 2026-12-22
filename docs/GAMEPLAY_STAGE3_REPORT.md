# Gameplay Stage 3 Report — Modular Construction

Status: first modular-construction slice implemented; additional art-backed component registrations remain pending department review.

## Implemented

- Added declarative `MachineLayout` as the layout entry point.
- Extended `StructureComponentRule` with minimum/maximum counts and coordinate-aware placement rules:
  - ANY, CASING, INTERIOR;
  - CENTER, CORNERS, FLOOR, INNER_WALL, CEILING.
- Preserved the legacy constructors and scan entry points for source compatibility.
- Extended `StructureRequirements` to validate exact/ranged counts, report missing/extra components, and expose registry-ID counts.
- Extended `StructureScanResult` with immutable component issues and installed component counts while preserving old constructors.
- Updated `StructureValidator` to reject misplaced, missing, excess and incompatible modules without forcing chunk loads.
- Updated the Surveyor's machine mode to use the standard layout, require exactly one interior Effect Console, locate its Block Entity and bind the validated bounds/profile/component IDs to that controller.
- Persisted the controller's structure binding, dimension, bounds, geometry profile, validation time and installed component IDs in Block Entity NBT.
- Added safe bounds validation when binding and loading persisted structure metadata.
- Added English and Russian diagnostics for missing, excess, incompatible and misplaced modules.
- Added a 3D Art handoff document with proposed future component IDs and placement/count contracts. These IDs are proposals only and have not been registered without Art review.

## Current standard layout

| Component | Count | Placement |
|---|---:|---|
| Effect Console | exactly 1 | Interior |

The standard layout currently uses the existing registered block. The validator and layout contract are ready to accept additional registered modules.

## Files created or changed

- `src/main/java/dev/beyondlimits/machine/MachineLayout.java`
- `src/main/java/dev/beyondlimits/structure/StructureComponentRule.java`
- `src/main/java/dev/beyondlimits/structure/StructureRequirements.java`
- `src/main/java/dev/beyondlimits/structure/StructureScanResult.java`
- `src/main/java/dev/beyondlimits/structure/StructureValidator.java`
- `src/main/java/dev/beyondlimits/item/SurveyorItem.java`
- `src/main/java/dev/beyondlimits/block/entity/EffectConsoleBlockEntity.java`
- `src/main/resources/assets/beyondlimits/lang/en_us.json`
- `src/main/resources/assets/beyondlimits/lang/ru_ru.json`
- `docs/GAMEPLAY_COMPONENT_HANDOFF.md`

## Remaining work

- 3D Art must review and confirm the proposed IDs: `energy_core`, `stabilizer`, `energy_relay`, `capacitor`.
- After approval, Gameplay will register the matching blocks/items and add their exact counts and positions to `MachineLayout`.
- Runtime construction tests are still required for missing casing, missing/extra components, wrong placement, incompatible blocks, multiple installations, and controller save/reload.
- Automatic invalidation on block changes is not yet implemented. Activation must revalidate the structure before committing an event.
- UI presentation of per-component statuses is not yet implemented.

## Build status

The latest Stage 3 snapshot at commit `c84f605ae75d7b4bac1d616c946d608ba0d04799` passed [GitHub Actions build #23](https://github.com/MrObama1488/BeyondLimits/actions/runs/51184176656). `gradle build --no-daemon` completed successfully and the mod JAR artifact was uploaded. This confirms compilation and packaging; in-game construction, save/reload and multiplayer behavior still require runtime QA.
