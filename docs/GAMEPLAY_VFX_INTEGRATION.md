# Gameplay ↔ VFX Engine 2.0 Integration

Target: Minecraft 1.21.1, NeoForge 21.1.172, Java 21.

## Ownership

Gameplay owns the authoritative decision to trigger a scene. The VFX engine owns scene registration, client simulation, visual layers, rendering, camera feedback and quality budgets.

Gameplay must not emit particle coordinates, invoke render classes, or maintain a parallel active-scene manager.

## Current integration

- `EffectConsoleMenu` validates the menu interaction and delegates preview requests to `VfxGameplayTrigger`.
- `VfxGameplayTrigger` validates that the origin chunk is already loaded and still contains an Effect Console.
- The trigger maps the console's selected profile to the client-registered IDs `showcase_0`, `showcase_1`, or `showcase_2`; the client bootstrap registers all three before freezing its registry.
- One `VfxSceneStartEvent` is created with dimension, world-space origin, deterministic seed and server game time.
- The event is sent through the shared `VfxNetwork.sendToPlayer` adapter to players within the showcase audience radius in the same server level.
- Clients resolve the registered scene and simulate its timeline locally. No per-particle network traffic is generated.

## Safety and lifecycle boundaries

- The server remains authoritative for trigger validation and audience selection.
- The trigger does not force-load chunks.
- The complete saved machine bounds are revalidated before every preview; unloaded chunks and changed/damaged structures reject the request.
- Each console has a 40-tick server-side preview cooldown. Cooldown state is runtime-only and keyed by the owning `ServerLevel`, so it is not persisted as world gameplay data.
- Cross-dimension delivery is rejected by the shared network adapter.
- The Gameplay adapter has no client-only imports and does not access renderer state.
- Quality selection remains client-side and cannot alter gameplay results.
- Scene completion is timeline-driven by the VFX client scene manager; its bounded active-scene capacity prevents unbounded client accumulation.
- The VFX client tick adapter clears transient scenes and GPU frames when the client world changes or disconnects. Renderer resource cleanup remains VFX runtime responsibility.
- Gameplay does not send individual stop packets: the current VFX transport contract exposes scene start only, while client timelines own natural completion.

## Follow-up work

1. Replace the showcase button with a gameplay event once the machine activation flow is finalized.
2. Connect dynamic structure validation to machine activation, not to the cosmetic renderer.
3. If gameplay activation replaces the preview button, move the same per-console cooldown policy to the authoritative machine activation service and add a canonical event identifier if cross-trigger deduplication becomes necessary.
4. Add integration tests for audience boundaries, invalid console positions and dimension isolation.
5. Verify behavior in an actual dedicated-server + multiplayer client run.
