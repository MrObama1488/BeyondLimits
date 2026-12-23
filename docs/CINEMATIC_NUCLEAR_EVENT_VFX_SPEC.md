# Beyond Limits — Cinematic Nuclear Event
## VFX Department composition specification

Status: Design handoff for VFX Engine 2.0; GPU integration is owned by Central Development.
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.

This document defines the first reference composition and its reusable visual responsibilities. It does not introduce a parallel renderer, shader loader, material system, or public runtime API. Any shared descriptor/API proposed here requires Central Development approval before implementation.

## 1. Composition principles

- Treat the event as one deterministic scene composed of independently addressable visual layers.
- Keep gameplay and world mutation out of the VFX composition. All layers are cosmetic.
- Drive every layer from scene time and normalized phase progress; avoid per-tick random reshuffling.
- Prefer continuous GPU geometry/material animation for large silhouettes. Use Minecraft particles only for fine debris and small secondary details.
- Keep exposure, glow, bloom-like halos, and camera feedback as separate optional contributions so unsupported graphics paths can degrade cleanly.
- Never describe particle clouds as true volumetric rendering. Until a volumetric shader path exists, label them as layered geometry or particle approximations.

## 2. Reference sequence

The following timings are a composition guide, not gameplay or real-world physical parameters. Overlap is intentional.

| Beat | Relative scene window | Visual intent | Independent layers |
|---|---:|---|---|
| Anticipation | 0–14 ticks | Focus attention and build contrast | energy gathering, restrained motes, camera anticipation |
| Flash | 13–18 | Short, controlled screen-bright event | exposure flash, core emissive shell, halo |
| Core expansion | 13–38 | Establish the central bright volume | inner core, hot outer shell, animated surface |
| Pressure-front reveal | 14–44 | Broad readable expanding silhouette | primary ring, secondary refractive/bright rim, ground dust skirt |
| Flame envelope | 14–42 | Transitional hot outer structure | shell geometry, breakup detail, upward streak accents |
| Rising column | 30–72 | Connect the lower event to the upper cloud | inner hot plume, mid smoke body, outer diffuse layer |
| Cloud crown | 32–76 | Establish the large mushroom-like silhouette | cap volume, underside roll, outer lobes, edge wisps |
| Residual atmosphere | 43–90 | Let the scene settle naturally | drifting ash, fading smoke, low-intensity embers, camera decay |

The exact tick windows should be reconciled with the current scene registry by the VFX lead and Central Development before changing shared timelines.

## 3. Reusable layer responsibilities

### Flash and exposure
- A brief emissive/exposure contribution with a fast rise and smooth decay.
- Must not permanently alter world lighting or leave exposure stuck after scene cancellation.
- Quality fallback: a small emissive core and restrained screen overlay, if the renderer supports it.

### Core and hot shell
- Separate inner and outer surfaces with independent radius, opacity/emission, and animation curves.
- Surface breakup must be temporally coherent; noise coordinates should be anchored to the scene seed and object space.
- Avoid uniform spherical particle distributions as the primary silhouette.

### Pressure-front geometry
- Separate leading rim, inner body, and ground-hugging dust contribution.
- Use smooth expansion and controlled thickness variation; avoid a single thin ring as the final presentation.
- Dust particles are secondary detail only.

### Flame envelope
- A continuous outer shape with animated breakup and a small number of accent streaks.
- Fade and fragment over time rather than switching abruptly between particle types.

### Smoke column
- Three independently tunable visual strata:
  1. Inner warm plume: narrower, brighter, faster upward motion.
  2. Mid smoke body: broad silhouette with coherent rolling motion.
  3. Outer diffuse layer: soft, low-contrast wisps that broaden and fade.
- Use object-space/time-coherent turbulence. Do not regenerate the spatial sample every frame.
- The column must visually connect to the cloud crown without a visible seam.

### Cloud crown
- Build the silhouette from a broad cap body, underside roll, several asymmetric lobes, and a diffuse edge.
- Keep asymmetry deterministic and stable through the animation.
- Avoid relying on repeated identical CLOUD/LARGE_SMOKE particles to define the main volume.

### Ash and residual detail
- Sparse, independently budgeted details with long, gentle drift.
- Must be the first layer reduced under frame pressure; never consume the budget required for the main silhouette.

### Camera feedback
- Keep the existing first-person-only, clamped, interpolated impulse model.
- Camera response is a supporting cue, not a substitute for readable geometry.
- Reset all impulses on scene/world teardown and when the scene is cancelled.

## 4. Proposed layer descriptor contract (requires Central approval)

A visual layer should be describable without binding it to a particular renderer:

- stable layer ID;
- scene ID and deterministic seed;
- start time and duration;
- normalized progress and easing;
- world-space origin and orientation;
- scalar intensity and size controls;
- material preset identifier;
- quality tier / optional-layer classification;
- cancellation and lifecycle ownership.

This is a proposal only. Do not add a competing descriptor class or change shared APIs until Central Development selects the canonical contract.

## 5. Quality behavior

| Profile | Main silhouette | Secondary layers | Detail |
|---|---|---|---|
| LOW | Keep core, pressure front, column and crown readable | Reduce outer strata and secondary rims | Sparse ash; no expensive optional shader path |
| MEDIUM | Keep all primary forms | Simplify turbulence and reduce secondary geometry | Moderate ash and embers |
| HIGH | Full primary composition | Full layered smoke and flame breakup | Full supported detail budget |
| ULTRA | Highest supported geometry/material fidelity | Highest supported layer complexity | Highest detail budget and optional supported post effects |

Quality must degrade by removing or simplifying optional detail first, not by shrinking the main event into an unreadable effect. ULTRA is not artificially capped to LOW hardware; adaptive runtime budgeting may still protect frame stability.

## 6. Performance and stability requirements

- Main forms use bounded geometry and explicit per-scene budgets.
- Optional detail has separate budgets and degradation priority.
- No per-particle network traffic; clients reconstruct cosmetic animation from the scene event.
- Deterministic seeds and stable object-space coordinates prevent temporal flicker.
- Every scene owns and releases its render resources and camera contributions.
- Dimension changes, disconnects, cancellation, and resource reloads must not leak state.
- Measure CPU submission, GPU frame time, transient allocations, and active-scene count separately.
- Verify LOW/MEDIUM/HIGH/ULTRA in actual Minecraft runs before visual acceptance.

## 7. Acceptance gates

A layer is not complete merely because Java compiles.

1. **Implemented:** code and resources exist behind the agreed API.
2. **Build verified:** the target Gradle build succeeds.
3. **Runtime verified:** the layer renders in Minecraft 1.21.1 with NeoForge 21.1.172.
4. **Visual accepted:** motion, silhouette, material response, transitions, and artifacts reviewed in captured gameplay.
5. **Performance accepted:** frame-time and memory behavior measured across all four quality profiles.

The current VFX branch has a deterministic scene/timeline foundation, network scene-start transport, particle fallback, quality presets, and camera feedback. Its current smoke, cloud, core, and pressure-front presentation remains a particle-based approximation. It has not yet passed in-game visual acceptance for the cinematic target.

## 8. Immediate VFX Department work

1. Preserve the existing scene/timeline and network boundaries.
2. Coordinate the proposed layer descriptor and render hooks with Central Development before touching shared interfaces.
3. Replace particle-defined primary silhouettes with the canonical GPU geometry path once approved.
4. Keep particle fallback for ash, embers, and sparse breakup details.
5. Add reference captures and measurable acceptance notes only after actual in-game runs.
