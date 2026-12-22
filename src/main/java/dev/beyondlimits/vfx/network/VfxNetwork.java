package dev.beyondlimits.vfx.network;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.vfx.core.VfxSceneStartEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Registration and server-side dispatch for compact VFX scene-start messages. */
@EventBusSubscriber(modid = BeyondLimits.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class VfxNetwork {
    private VfxNetwork() {}

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                VfxSceneStartPayload.TYPE,
                VfxSceneStartPayload.STREAM_CODEC,
                VfxNetwork::handleSceneStart);
    }

    private static void handleSceneStart(
            VfxSceneStartPayload payload, IPayloadContext context) {
        // Payload handlers run on the game thread by default. Keep client-only references
        // behind the physical-side check: NeoForge 1.21 no longer provides DistExecutor.
        if (FMLEnvironment.dist == Dist.CLIENT) {
            dev.beyondlimits.vfx.client.VfxClientPayloadHandler.handle(payload);
        }
    }

    /** Sends one scene-start event to one selected player, never individual particle updates. */
    public static void sendToPlayer(ServerPlayer player, VfxSceneStartEvent event) {
        if (player == null || event == null) return;
        String playerDimension = player.serverLevel().dimension().location().toString();
        if (!playerDimension.equals(event.dimensionId())) return;
        PacketDistributor.sendToPlayer(player, new VfxSceneStartPayload(event));
    }
}
