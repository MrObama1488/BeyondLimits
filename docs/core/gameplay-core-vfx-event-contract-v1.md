# Beyond Limits — Gameplay / Core / VFX Event Contract (document revision 1; proposed wire protocol v2)

**Document revision:** 1 (this specification document).  
**Wire protocol generation:** 2 (proposed incompatible network envelope; not implemented).  
**Status:** Central integration proposal; awaiting Gameplay and VFX review.
**Target:** Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21.
**Scope:** Server-authoritative event description and compact client synchronization.
**Non-goal:** This contract does not expose shaders, RenderType, particles, GPU buffers, or renderer implementation to Gameplay.

## 1. Responsibility split

### Gameplay owns
- Machine state and all gameplay preconditions.
- Whether an activation is valid and when it occurs.
- The authoritative world position, dimension, and gameplay outcome.
- The semantic scene key to request (for example, a registered activation scene).
- Gameplay persistence, energy, cooldowns, and world mutation.

### Core / Integration owns
- Stable event identity and event lifecycle transport.
- Payload encoding/decoding, protocol version, bounds checks, recipient selection, and duplicate rejection.
- Routing the immutable event to the client-side VFX adapter.
- Diagnostics and compatibility behavior.

### VFX owns
- Scene registry and scene key resolution.
- Timeline, phase composition, GPU/particle implementation, local quality, distance culling, and render fallbacks.
- Visual-only handling of start/stop/cancel events.
- Resource and shader lifecycle.

Gameplay sends a semantic event request. It must not know about shader IDs, textures, RenderType, particle classes, or GPU buffers.

## 2. Canonical event shape

Proposed transport-neutral event:

```text
SceneEvent
  eventId: UUID                 // unique per scene event; same ID for all recipients
  action: START | STOP | CANCEL
  sceneId: ResourceLocation     // stable registered VFX scene key
  dimensionId: ResourceLocation
  origin: (double x, double y, double z)
  seed: long                    // deterministic visual variation
  startGameTime: long           // authoritative dimension game time
  parameters:
    intensity: float            // finite, clamped [0, 2]
    scale: float                // finite, clamped [0.1, 4]
    flags: int                  // reserved bit flags; unknown bits ignored
```

The exact parameter set must remain small and fixed-width. Do not serialize arbitrary maps, NBT trees, particle lists, or per-frame updates. New fields require an explicit protocol version change and compatibility review.

### Validation rules
- IDs must be namespaced, non-empty, and length-bounded before serialization.
- Coordinates must be finite and within the server world's legal horizontal border and build-height range.
- Seed and game time are fixed-width values; negative game time is invalid.
- Float inputs must be finite before clamping; NaN and infinity are rejected, not silently propagated.
- START requires a known scene key and a valid origin.
- STOP / CANCEL refer to the same eventId; clients ignore unknown IDs safely.
- Payload handlers execute on the appropriate game thread and do not touch world state from arbitrary threads.

## 3. Wire protocol — proposed generation 2

The document revision (`1`) and the wire protocol generation (`2`) are independent version numbers. This file is revision 1 of the specification; it proposes wire generation 2 because the current v1 payload shape cannot represent the event UUID and lifecycle contract without an incompatible change.
- Use the NeoForge payload registrar version string as the protocol generation (current branch uses "1"; proposed incompatible envelope is "2").
- Register payload codecs on both logical sides as required by NeoForge's play protocol.
- Keep the payload compact (target under 128 bytes before framing).
- One event packet per recipient per scene lifecycle transition; never one packet per particle, phase, or render frame.
- Server chooses recipients by dimension and configured audience distance. A recipient in another dimension must never receive the event.
- The event UUID is generated once on the server and reused for all recipients.
- Client duplicate cache is bounded (suggested 512 recent UUIDs), with FIFO/LRU eviction; clear transient IDs when leaving a server/world.
- Client rejects mismatched dimensions, malformed identifiers, out-of-range values, and duplicate event IDs before calling VFX.
- Server-side request rate limits remain Gameplay-owned where they represent machine cooldowns; transport-level flood protection remains Core-owned.

## 4. Client boundary

Common/server code must not statically depend on net.minecraft.client.*, Minecraft, ShaderInstance, or any class under a client-only renderer package.

Use a dedicated client-only adapter/registration boundary for payload delivery. The common payload type and codec contain only common Minecraft/NeoForge/network types and immutable primitive/identifier data.

The client adapter converts the transport event into the VFX runtime's scene command. The VFX runtime owns local scene handles and render state. The server never receives client scene handles or local quality settings.

## 5. Lifecycle semantics
- START: creates one client scene if the event is valid, unseen, and the scene key exists.
- STOP: ends the matching scene early and releases scene-scoped visual state.
- CANCEL: terminates the matching scene and restores any temporary client presentation state.
- Natural timeline completion also releases the scene.
- Client world replacement, disconnect, or dimension change clears active scenes and duplicate caches.
- Missing optional scene definitions or optional shaders must not crash the client; log once and degrade to a safe fallback/no-op.
- A late START packet uses authoritative startGameTime to catch up deterministically. If the scene has already completed, do not start it.

## 6. Current implementation gap (observed on active PR #5)

The current VfxSceneStartEvent and VfxSceneStartPayload already carry scene ID, dimension, origin, seed, and server game time. This is a useful first slice, but:
- There is no event UUID, so duplicate delivery cannot be identified robustly.
- There is no explicit stop/cancel lifecycle message.
- The scene event type currently lives in dev.beyondlimits.vfx.core, causing Gameplay to import a VFX-owned package.
- The current payload registrar uses protocol generation "1"; changing its wire shape requires a coordinated version bump.
- The current client runner accepts every repeated start as a new local scene, subject only to active-scene capacity.
- The current event validates finite coordinates but does not validate world border/build-height bounds at the server dispatch boundary.

Do not independently change PR #5's payload or VFX runtime. Agree the proposed wire generation 2 migration with both owners first.

## 7. Migration plan
1. Gameplay confirms the semantic trigger and parameters it needs; Gameplay remains the owner of machine validation/cooldown.
2. VFX confirms scene key semantics and whether START/STOP/CANCEL map to its runner lifecycle.
3. Core introduces the transport-neutral event API and v2 network adapter on central/core-integration.
4. Gameplay switches from direct VFX-package imports to the Core API in a coordinated PR.
5. VFX adapts its client runtime to consume the shared event and deduplicate by UUID.
6. Keep v1 compatibility only if a real mixed-version deployment is required; otherwise treat protocol v2 as an atomic mod-version change.
7. Test single-player, dedicated server, two-player same-dimension, cross-dimension rejection, duplicate packet, malformed payload, late join/late packet, disconnect, and resource reload.

## 8. Required review responses
- Gameplay: confirm scene request call site, semantic parameters, and which state/cooldowns remain authoritative.
- VFX: confirm scene lifecycle support, dedupe ownership, and client adapter entry point.
- QA: add reproducible tests for event validation, duplicate handling, bounds, and multi-client routing.