package dev.beyondlimits.vfx.network;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.vfx.core.VfxSceneStartEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.Dist;
import net.neoforged.fml.DistExecutor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Registration and server-side dispatch for compact VFX scene-start messages. */
public final class VfxNetwork {
    private VfxNetwork() {}

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(VfxNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                VfxSceneStartPayload.TYPE,
                VfxSceneStartPayload.STREAM_CODEC,
                VfxNetwork::handleSceneStart);
    }

    private static void handleSceneStart(
            VfxSceneStartPayload payload, IPayloadContext context) {
        // PayloadRegistrar's default handler thread is the game thread.
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> dev.beyondlimits.vfx.client.VfxClientPayloadHandler.handle(payload));
    }

    /** Sends one scene-start event to one selected player, never individual particle updates. */
    public static void sendToPlayer(ServerPlayer player, VfxSceneStartEvent event) {
        if (player == null || event == null) return;
        PacketDistributor.sendToPlayer(player, new VfxSceneStartPayload(event));
    }
}
