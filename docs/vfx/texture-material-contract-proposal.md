# VFX Engine 2.0 — Textured Material Contract Proposal

Status: PROPOSAL — requires Central Development approval before runtime implementation.
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.
Owner: 3D Art (asset semantics); Central Development (runtime API, GPU layout, shader and resource lifecycle).

## 1. Current compatibility boundary

The audited Central Development HEAD at this revision is `98319e38be4ffc66c556d32951f29802c5e020dc` (`Document VFX effect-specific material requirements`). Central Development has documented effect-specific mask roles and animation requirements, including distinct non-additive coverage for smoke/cloud and additive treatment only for explicitly emissive layers. The shader JSON still declares no samplers and only Position/Color attributes; the new silhouette previews therefore remain offline assets until a UV/sampler contract is implemented..