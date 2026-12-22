# VFX Engine 2.0 — Textured Material Contract Proposal

Status: PROPOSAL — requires Central Development approval before runtime implementation.
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.
Owner: 3D Art (asset semantics); Central Development (runtime API, GPU layout, shader and resource lifecycle).

## 1. Current compatibility boundary

The audited Central Development HEAD at this revision is `98319e38be4ffc66c556d32951f29802c5e020dc` (`Document VFX effect-specific material requirements`). Central Development has documented effect-specific mask roles and animation requirements, including distinct non-additive coverage for smoke/cloud and additive treatment only for explicitly emissive layers. The shader JSON still declares no samplers and only Position/Color attributes; the new silhouette previews therefore remain offline assets until a UV/sampler contract is implemented..

## 2026-12-23 Central Development contract audit

Central Development published docs/vfx/texture-material-contract-v1.md on
central/vfx-texture-contract at
94b3c3b7ab256d2abcde5b083f99dfd2695a21ca. This canonical interface decision
supersedes the proposed POSITION_COLOR_TEX naming above. The accepted initial
input is a separate textured pass using position, UV0, vertex RGBA tint, and
one Sampler0 RGBA texture. The existing POSITION_COLOR glow pass remains the
fallback; 3D Art must not add samplers or invent a parallel material registry.

Central's central/vfx-textured-soft-mask branch at
197cb3a1aee86d4acf9224485e20c13b43fbadc8 contains a first core-bloom soft-mask
implementation with POSITION_TEX_COLOR and Sampler0. It is a narrow additive
core-bloom slice, not an approved smoke/cloud translucent material path.
Therefore parallax cloud PNGs remain offline source previews and must not enter
runtime resources until Central/QA confirm cloud blending, reload/fallback,
sorting, profile budgets, and in-game visual acceptance.
