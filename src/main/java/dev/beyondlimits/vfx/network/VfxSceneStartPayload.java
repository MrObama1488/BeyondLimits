package dev.beyondlimits.vfx.network;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.vfx.core.VfxSceneStartEvent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Compact client-bound transport representation of a scene start. */
public record VfxSceneStartPayload(
        String sceneId,
        String dimensionId,
        double x,
        double y,
        double z,
        Clock clock) implements CustomPacketPayload {

    private static final int MAX_ID_LENGTH = 128;

    public static final Type<VfxSceneStartPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(BeyondLimits.MOD_ID, "vfx_scene_start"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Clock> CLOCK_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, Clock::seed,
                    ByteBufCodecs.VAR_LONG, Clock::startGameTime,
                    Clock::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, VfxSceneStartPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), VfxSceneStartPayload::sceneId,
                    ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), VfxSceneStartPayload::dimensionId,
                    ByteBufCodecs.DOUBLE, VfxSceneStartPayload::x,
                    ByteBufCodecs.DOUBLE, VfxSceneStartPayload::y,
                    ByteBufCodecs.DOUBLE, VfxSceneStartPayload::z,
                    CLOCK_CODEC, VfxSceneStartPayload::clock,
                    VfxSceneStartPayload::new);

    public VfxSceneStartPayload {
        if (sceneId == null || sceneId.isBlank() || sceneId.length() > MAX_ID_LENGTH) {
            throw new IllegalArgumentException("Invalid VFX scene id");
        }
        if (dimensionId == null || dimensionId.isBlank() || dimensionId.length() > MAX_ID_LENGTH) {
            throw new IllegalArgumentException("Invalid VFX dimension id");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("VFX origin must contain finite coordinates");
        }
        if (clock == null || clock.startGameTime() < 0L) {
            throw new IllegalArgumentException("Invalid VFX scene clock");
        }
    }

    public VfxSceneStartPayload(VfxSceneStartEvent event) {
        this(event.sceneId(), event.dimensionId(), event.x(), event.y(), event.z(),
                new Clock(event.seed(), event.startGameTime()));
    }

    public long seed() {
        return clock.seed();
    }

    public long startGameTime() {
        return clock.startGameTime();
    }

    public VfxSceneStartEvent toEvent() {
        return new VfxSceneStartEvent(sceneId, dimensionId, x, y, z, seed(), startGameTime());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record Clock(long seed, long startGameTime) {}
}
