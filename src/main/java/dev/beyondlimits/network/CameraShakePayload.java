package dev.beyondlimits.network;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.client.ClientCameraEffects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.DistExecutor;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client cosmetic camera impulse for a Beyond Limits showcase. */
public record CameraShakePayload(float intensity, int durationTicks) implements CustomPacketPayload {
    public static final Type<CameraShakePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(BeyondLimits.MOD_ID, "camera_shake"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CameraShakePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, CameraShakePayload::intensity,
                    ByteBufCodecs.VAR_INT, CameraShakePayload::durationTicks,
                    CameraShakePayload::new
            );

    public CameraShakePayload {
        if (!Float.isFinite(intensity)) {
            intensity = 0.0F;
        }
        intensity = Math.max(0.0F, Math.min(2.0F, intensity));
        durationTicks = Math.max(1, Math.min(60, durationTicks));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = BeyondLimits.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void registerPayloads(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(TYPE, STREAM_CODEC,
                    (payload, context) -> DistExecutor.unsafeRunWhenOn(
                            Dist.CLIENT,
                            () -> () -> ClientCameraEffects.trigger(payload.intensity(), payload.durationTicks())
                    ));
        }
    }
}
