package dev.beyondlimits.vfx.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.beyondlimits.BeyondLimits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;

/**
 * Direct-geometry VFX pass.
 *
 * Stable GPU line geometry complements the turbulent particle layers. When the
 * custom shader has loaded, geometry is drawn with additive blending; vanilla
 * lines remain a safe fallback during startup or resource reload.
 */
@EventBusSubscriber(modid = BeyondLimits.MOD_ID, value = Dist.CLIENT)
public final class VfxGpuGeometryRenderer {
    private static final int SEGMENTS = 64;
    private static final RenderType GLOW_LINES = RenderType.create(
            "beyondlimits:vfx_glow_lines",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.LINES,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(VfxShaderRegistry::glowShader))
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setLineState(RenderStateShard.DEFAULT_LINE)
                    .createCompositeState(false)
    );
    private static volatile List<VfxClientSceneRunner.SceneFrame> frames = List.of();

    private VfxGpuGeometryRenderer() {}

    public static void setFrames(List<VfxClientSceneRunner.SceneFrame> nextFrames) {
        frames = nextFrames == null ? List.of() : List.copyOf(nextFrames);
    }

    public static void clear() {
        frames = List.of();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        List<VfxClientSceneRunner.SceneFrame> snapshot = frames;
        if (snapshot.isEmpty() || event.getPoseStack() == null) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;

        PoseStack poseStack = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);

        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        RenderType renderType = VfxShaderRegistry.glowShader() == null
                ? RenderType.lines() : GLOW_LINES;
        VertexConsumer lines = buffers.getBuffer(renderType);
        PoseStack.Pose pose = poseStack.last();

        for (VfxClientSceneRunner.SceneFrame frame : snapshot) {
            if (!minecraft.level.dimension().location().toString().equals(frame.dimensionId())) continue;
            if (minecraft.player.distanceToSqr(frame.x(), frame.y(), frame.z()) > 96.0D * 96.0D) continue;
            renderFrame(lines, pose, frame);
        }

        buffers.endBatch(renderType);
        poseStack.popPose();
    }

    private static void renderFrame(VertexConsumer out, PoseStack.Pose pose,
                                    VfxClientSceneRunner.SceneFrame frame) {
        double x = frame.x();
        double y = frame.y() + 1.0D;
        double z = frame.z();
        double progress = clamp(frame.progress(), 0.0D, 1.0D);
        double time = frame.elapsedTicks();
        double scale = frame.quality().visualRadius()
                * (frame.sceneId().endsWith("_2") ? 1.35D
                : frame.sceneId().endsWith("_0") ? 0.82D : 1.0D);
        int alpha = frame.quality().glowIntensity() >= 1.0D ? 210 : 160;

        switch (frame.phaseId()) {
            case "pulse" -> {
                double radius = (0.65D + progress * 5.0D) * scale;
                ring(out, pose, x, y + progress * 0.65D, z, radius,
                        time * 0.028D, 0.10F, 0.82F, 1.0F, alpha);
                ring(out, pose, x, y + 0.12D + progress * 0.65D, z, radius * 0.82D,
                        -time * 0.021D, 0.35F, 0.55F, 1.0F, alpha / 2);
            }
            case "shockwave" -> {
                double eased = progress * progress * (3.0D - 2.0D * progress);
                double radius = (0.6D + eased * 7.5D) * scale;
                ring(out, pose, x, y + 0.10D * scale, z, radius,
                        time * 0.012D, 0.96F, 0.99F, 1.0F, alpha);
                ring(out, pose, x, y + 0.22D * scale, z, radius * 0.91D,
                        -time * 0.009D, 1.0F, 0.30F, 0.08F, alpha * 3 / 4);
            }
            case "core_bloom" -> {
                double radius = (0.25D + progress * 2.25D) * scale;
                ring(out, pose, x, y, z, radius, time * 0.01D,
                        0.94F, 0.98F, 1.0F, alpha);
                ringVertical(out, pose, x, y, z, radius, time * 0.008D,
                        0.35F, 0.82F, 1.0F, alpha * 3 / 4, true);
                ringVertical(out, pose, x, y, z, radius, -time * 0.008D,
                        1.0F, 0.38F, 0.10F, alpha * 3 / 4, false);
            }
            case "crown" -> {
                double radius = (1.0D + progress * 2.0D) * scale;
                double crownY = y + (5.0D + progress) * scale;
                ring(out, pose, x, crownY, z, radius, time * 0.018D,
                        1.0F, 0.34F, 0.10F, alpha);
                ring(out, pose, x, crownY + 0.12D * scale, z, radius * 0.72D,
                        -time * 0.026D, 1.0F, 0.78F, 0.30F, alpha * 3 / 4);
            }
            case "mushroom_cap" -> {
                double growth = progress * progress * (3.0D - 2.0D * progress);
                double capY = y + (5.0D + growth * 3.2D) * scale;
                double radius = (0.9D + growth * 4.2D) * scale;
                ring(out, pose, x, capY, z, radius, time * 0.008D,
                        1.0F, 0.40F, 0.12F, alpha);
                ring(out, pose, x, capY - 0.20D * scale, z, radius * 0.82D,
                        -time * 0.006D, 0.95F, 0.82F, 0.58F, alpha / 2);
            }
            default -> { }
        }
    }

    private static void ring(VertexConsumer out, PoseStack.Pose pose,
                             double x, double y, double z, double radius,
                             double rotation, float red, float green, float blue, int alpha) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = rotation + Math.PI * 2.0D * i / SEGMENTS;
            double a1 = rotation + Math.PI * 2.0D * (i + 1) / SEGMENTS;
            vertex(out, pose, x + Math.cos(a0) * radius, y, z + Math.sin(a0) * radius,
                    red, green, blue, alpha);
            vertex(out, pose, x + Math.cos(a1) * radius, y, z + Math.sin(a1) * radius,
                    red, green, blue, alpha);
        }
    }

    private static void ringVertical(VertexConsumer out, PoseStack.Pose pose,
                                     double x, double y, double z, double radius,
                                     double rotation, float red, float green, float blue,
                                     int alpha, boolean xyPlane) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = rotation + Math.PI * 2.0D * i / SEGMENTS;
            double a1 = rotation + Math.PI * 2.0D * (i + 1) / SEGMENTS;
            double x0 = xyPlane ? Math.cos(a0) * radius : 0.0D;
            double y0 = Math.sin(a0) * radius;
            double z0 = xyPlane ? 0.0D : Math.cos(a0) * radius;
            double x1 = xyPlane ? Math.cos(a1) * radius : 0.0D;
            double y1 = Math.sin(a1) * radius;
            double z1 = xyPlane ? 0.0D : Math.cos(a1) * radius;
            vertex(out, pose, x + x0, y + y0, z + z0, red, green, blue, alpha);
            vertex(out, pose, x + x1, y + y1, z + z1, red, green, blue, alpha);
        }
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose,
                               double x, double y, double z,
                               float red, float green, float blue, int alpha) {
        out.addVertex(pose, (float) x, (float) y, (float) z)
                .setColor(channel(red), channel(green), channel(blue), alpha)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
