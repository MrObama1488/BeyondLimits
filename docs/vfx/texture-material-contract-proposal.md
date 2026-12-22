# VFX Engine 2.0 — Textured Material Contract Proposal

Status: PROPOSAL — requires Central Development approval before runtime implementation.
Target: Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.
Owner: 3D Art (asset semantics); Central Development (runtime API, GPU layout, shader and resource lifecycle).

## 1. Current compatibility boundary

The audited Central Development HEAD at this revision is `01eef7fe448651cf4dac7612460c6a26950a9550` (`Add seamless multi-scale density to procedural smoke shells`). The latest Central change introduces seamless multi-scale density in procedural smoke shells. The shader contract still has no samplers or UV attributes, so layered cloud PNG flipbooks remain offline art-review sources pending an approved texture path.