# Core / Integration — Architecture Audit

**Audit date:** 2026-12-23  
**Target:** Minecraft Java 1.21.1 / NeoForge 21.1.172 / Java 21  
**Mod ID:** `beyondlimits`  
**Audited base:** `main` at `7719a7e58ed5d9208287ae08b318720d2ae9a05c`

## 1. Repository and build baseline

- Repository: `MrObama1488/BeyondLimits`
- Default branch: `main`
- Build: Gradle, NeoForge ModDev plugin `2.0.107`
- Java toolchain: 21
- Minecraft: 1.21.1
- NeoForge: 21.1.172
- Mod version: 0.1.0
- Main source root: `src/main/java/dev/beyondlimits`
- The existing Gradle configuration is already aligned with the required platform; do not replace it as part of architectural cleanup.

## 2. Current main-branch package map

| Package | Current responsibility |
|---|---|
| `dev.beyondlimits` | Mod entry point and registration bootstrap |
| `block` | Gameplay block behavior |
| `client` | Client-only screens, camera response, showcase/ticker |
| `item` | Surveyor item and interaction |
| `menu` | Effect console menu |
| `network` | Current custom payload(s) |
| `registry` | Blocks, items, creative tabs, menus |
| `structure` | Structure scan, validation, persisted scan data |

The package map is a snapshot, not a mandate to move every existing class immediately. Refactors must be incremental and preserve working gameplay.

## 3. Existing integration observations

1. The mod entry point registers blocks, items, creative tabs, and menus directly. There is not yet a distinct Core/Integration bootstrap boundary.
2. `CameraShakePayload` is a server-to-client cosmetic payload with a registrar version string of `1`. Its constructor clamps values, but the contract currently has no scene/event ID, dimension, origin, or duplicate-event protection.
3. The current payload handler imports and calls a client implementation from the networking package. Future common/server networking code must not acquire hard class dependencies on client-only rendering classes.
4. Client setup is isolated with `Dist.CLIENT`, which is the correct direction for client-only registration.
5. The main branch contains a compact working mod foundation; avoid broad package churn while Gameplay and VFX branches are active.

## 4. Active department work at audit time

All seven listed PRs were open and marked draft/WIP at the time of this audit. No PR is approved for merge by this document.

| PR | Branch | Scope | Audit note |
|---|---|---|---|
| #1 | `vfx/engine-architecture` | VFX Engine 2.0 architecture foundation | Establishes composition and renderer requirements; shared runtime API requires Central approval. |
| #2 | `gameplay/structure-scan-hardening` | Structure scan hardening | Gameplay-owned structure and validation changes. |
| #3 | `3d-art/visual-overhaul` | 3D models and textures | Asset-side work; no Java API ownership. |
| #5 | `gameplay/vfx-engine-integration` | Gameplay/VFX integration | Includes gameplay-side integration and camera feedback work; inspect overlap with #1 before merge. |
| #6 | `central/vfx-texture-contract` | VFX texture/material contract v1 | Central-owned proposal; preserve as the source of texture semantics pending review. |
| #8 | `central/vfx-preview-validation-art` | Procedural preview-mask validation | Tooling and validation tests; preview assets are explicitly not runtime assets. |
| #9 | `central/vfx-textured-soft-mask` | First textured GPU soft-mask pass | Separate optional textured pass; color-only fallback is intended to remain intact. |

## 5. CI snapshot

Recent GitHub Actions results observed during the audit:

- PR #9 textured VFX pass: latest run succeeded after earlier failures; this validates the configured Gradle build for that commit, not in-game shader appearance or resource reload.
- PR #5 Gameplay/VFX integration: build succeeded.
- PR #1 VFX architecture foundation: build succeeded.
- PR #3 3D Art overhaul: latest observed build succeeded.
- PR #8 preview-mask validator: still requires its own test workflow result to be checked independently.
- PR #2 structure scan hardening: still requires its own latest CI result to be checked independently.

A successful CI build is not proof of client-side rendering correctness. Shader compilation/loading, texture reload, dedicated-server startup, and multiplayer behavior require runtime validation.

## 6. Ownership boundaries

- **Gameplay:** authoritative machine state, energy, structure validation, activation rules, world consequences, and gameplay persistence.
- **Core/Integration:** shared contracts, registration boundaries, network protocol, compatibility, resource validation infrastructure, configuration boundaries, diagnostics, and integration.
- **VFX:** visual scene composition, render passes, shaders, materials, client-side visual lifecycle, and visual quality profiles.
- **3D Art:** models, textures, UVs, and asset metadata.
- **QA:** reproducible build/runtime checks, regression coverage, performance observations, and compatibility evidence.

Core must not create a second machine state machine or a competing renderer. Gameplay must not depend on GPU internals. Server/common packages must not import client-only classes.

## 7. Immediate technical risks / decisions

1. **Network event identity:** introduce a versioned scene-event envelope with a stable event ID, dimension, origin, event type, and bounded parameters. Server remains authoritative; clients reject duplicates and malformed/out-of-range data.
2. **Client isolation:** common payload registration and server code must be safe on a dedicated server. Dispatch to client handlers through a client-only registration/handler boundary.
3. **VFX contract:** keep the existing color-only pass as fallback. Textured rendering remains optional until shader registration, texture lifecycle, resource reload, and in-client rendering are verified.
4. **Resource manifests:** preview-only PNGs must never be silently promoted to runtime resources. Runtime manifests must document dimensions, RGBA8/channel semantics, alpha meaning, sampling, quality tier, deterministic source, and checksum.
5. **PR integration:** several PRs are stacked on non-main bases. Review and rebase/retarget dependencies deliberately; do not merge drafts or change other departments' files without coordination.

## 8. Next audit/implementation steps

1. Inspect the complete diffs and file ownership of active PRs, especially #1, #5, #6, and #9.
2. Publish the shared event/network contract and obtain Gameplay/VFX agreement.
3. Add client-safe network dispatch and validation without changing gameplay behavior.
4. Add automated resource-manifest validation and dedicated-server/build checks.
5. Validate integration on a clean branch based on the latest approved main; do not merge any PR without Central Coordinator approval.
