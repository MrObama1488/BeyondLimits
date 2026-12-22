package dev.beyondlimits.vfx.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.vfx.config.VfxQuality;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;

/**
 * First textured VFX material pass. Adds a camera-facing soft mask over the
 * existing core-bloom geometry while leaving the color-only renderer untouched.
 */
@EventBusSubscriber(modid = BeyondLimits.MOD_ID, value = Dist.CLIENT)
public final class VfxTexturedSoftMaskRenderer {
    private static final RenderType SOFT_MASK = RenderType.create(
            "beyondlimits:vfx_soft_mask",
            DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(
                            VfxTexturedShaderRegistry::softMaskShader))
                    .setTextureState(new RenderStateShard.TextureStateShard(
                            VfxSoftMaskTexture.TEXTURE_ID, false, false))
                    .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false)
    );

    private VfxTexturedSoftMaskRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (event.getPoseStack() == null || VfxTexturedShaderRegistry.softMaskShader() == null) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;

        VfxSoftMaskTexture.ensureRegistered();
        List<VfxClientSceneRunner.SceneFrame> frames = VfxClientRuntime.collectFrames(
                minecraft.level.getGameTime(), minecraft.getTimer().getGameTimeDeltaPartialTick(false)
        );
        if (frames.isEmpty()) return;

        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(SOFT_MASK);

        for (VfxClientSceneRunner.SceneFrame frame : frames) {
            if (!"core_bloom".equals(frame.phaseId())) continue;
            if (!minecraft.level.dimension().location().toString().equals(frame.dimensionId())) continue;
            if (minecraft.player.distanceToSqr(frame.x(), frame.y(), frame.z()) > 64.0D * 64.0D) continue;

            float progress = clamp(frame.progress());
            float envelope = (float) Math.sin(Math.PI * progress);
            if (envelope <= 0.001F) continue;

            VfxQuality quality = frame.quality();
            float radius = (0.95F + progress * 1.8F) * quality.visualRadius();
            float alpha = Math.min(0.72F, envelope * 0.58F * quality.glowIntensity());

            poseStack.pushPose();
            poseStack.translate(frame.x() - camera.x, frame.y() + 1.0D - camera.y,
                    frame.z() - camera.z);
            poseStack.mulPose(event.getCamera().rotation());
            emitQuad(out, poseStack.last(), radius, alpha);
            poseStack.popPose();
        }

        buffers.endBatch(SOFT_MASK);
    }

    private static void emitQuad(VertexConsumer out, PoseStack.Pose pose, float radius, float alpha) {
        out.addVertex(pose, -radius, -radius, 0.0F).setColor(255, 255, 255, (int) (alpha * 255)).setUv(0.0F, 1.0F);
        out.addVertex(pose, radius, -radius, 0.0F).setColor(255, 255, 255, (int) (alpha * 255)).setUv(1.0F, 1.0F);
        out.addVertex(pose, radius, radius, 0.0F).setColor(255, 255, 255, (int) (alpha * 255)).setUv(1.0F, 0.0F);
        out.addVertex(pose, -radius, radius, 0.0F).setColor(255, 255, 255, (int) (alpha * 255)).setUv(0.0F, 0.0F);
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
