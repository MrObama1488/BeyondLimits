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
    private static final RenderType GLOW_SURFACES = RenderType.create(
            "beyondlimits:vfx_glow_surfaces",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            1024,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(VfxShaderRegistry::glowShader))
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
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
        VertexConsumer surfaces = VfxShaderRegistry.glowShader() == null
                ? null : buffers.getBuffer(GLOW_SURFACES);
        PoseStack.Pose pose = poseStack.last();

        for (VfxClientSceneRunner.SceneFrame frame : snapshot) {
            if (!minecraft.level.dimension().location().toString().equals(frame.dimensionId())) continue;
            if (minecraft.player.distanceToSqr(frame.x(), frame.y(), frame.z()) > 96.0D * 96.0D) continue;
            renderFrame(lines, pose, frame);
            if (surfaces != null) renderSurfaceFrame(surfaces, pose, frame);
        }

        buffers.endBatch(renderType);
        if (surfaces != null) buffers.endBatch(GLOW_SURFACES);
        poseStack.popPose();
    }

    /**
     * Filled additive surfaces complement the line pass. These broad ribbons provide
     * readable width and layered energy without relying on thousands of particles.
     */
    private static void renderSurfaceFrame(VertexConsumer out, PoseStack.Pose pose,
                                           VfxClientSceneRunner.SceneFrame frame) {
        double x = frame.x();
        double y = frame.y() + 1.0D;
        double z = frame.z();
        double progress = clamp(frame.progress(), 0.0D, 1.0D);
        double time = frame.elapsedTicks();
        double scale = frame.quality().visualRadius()
                * (frame.sceneId().endsWith("_2") ? 1.35D
                : frame.sceneId().endsWith("_0") ? 0.82D : 1.0D);

        switch (frame.phaseId()) {
            case "shockwave" -> {
                double eased = progress * progress * (3.0D - 2.0D * progress);
                double radius = (0.6D + eased * 7.5D) * scale;
                double width = (0.16D + 0.34D * (1.0D - progress)) * scale;
                int alpha = (int) (112.0D * (1.0D - progress) * frame.quality().glowIntensity());
                ringRibbon(out, pose, x, y + 0.075D * scale, z, radius,
                        width, time * 0.012D, 1.0F, 0.78F, 0.46F, segments(frame), alpha);
                ringRibbon(out, pose, x, y + 0.105D * scale, z, radius * 0.91D,
                        width * 0.42D, -time * 0.009D, 1.0F, 0.30F, 0.08F, segments(frame), alpha * 3 / 4);
            }
            case "pulse" -> {
                double radius = (0.65D + progress * 5.0D) * scale;
                int alpha = (int) (72.0D * (1.0D - progress) * frame.quality().glowIntensity());
                ringRibbon(out, pose, x, y + progress * 0.65D, z, radius,
                        0.075D * scale, time * 0.028D, 0.16F, 0.72F, 1.0F, segments(frame), alpha);
            }
            case "smoke_column" -> {
                double plumeProgress = smokeColumnProgress(time);
                double growth = smoothstep(plumeProgress);
                double height = smokeColumnHeight(plumeProgress, scale);
                double baseRadius = smokeColumnBaseRadius(plumeProgress, scale);
                int alpha = (int) (34.0D * (1.0D - progress * 0.22D)
                        * frame.quality().glowIntensity());
                smokeShell(out, pose, x, y, z, height, baseRadius * 0.92D,
                        time, segments(frame), 0.72F, 0.76F, 0.78F, alpha);
                smokeShell(out, pose, x, y, z, height * 0.96D, baseRadius * 0.66D,
                        time * 0.83D + 1.7D, segments(frame), 0.48F, 0.53F, 0.56F, alpha * 3 / 4);
                smokeShell(out, pose, x, y, z, height * 0.82D, baseRadius * 0.38D,
                        time * 1.19D + 3.1D, segments(frame), 0.86F, 0.83F, 0.76F, alpha / 2);
            }
            case "mushroom_cap" -> {
                double growth = smoothstep(progress);
                // Both phases sample one scene-time plume curve. The cap base follows
                // the same column height that smokeShell uses on this render frame.
                double plumeProgress = smokeColumnProgress(time);
                double plumeHeight = smokeColumnHeight(plumeProgress, scale);
                double plumeRadius = smokeColumnBaseRadius(plumeProgress, scale);
                double capY = y + plumeHeight * 0.94D;
                double neckBottomY = y + plumeHeight * 0.72D;
                double radius = (0.9D + growth * 4.2D) * scale;
                int alpha = (int) (54.0D * (1.0D - progress * 0.55D)
                        * frame.quality().glowIntensity());
                int domeAlpha = (int) (alpha * 0.72D);
                // The connector overlaps the upper smoke plume and terminates at the
                // crown base, avoiding a phase-progress-dependent vertical gap.
                crownNeckShell(out, pose, x, neckBottomY, z, capY,
                        plumeRadius * 0.78D, radius * 0.64D, time, segments(frame),
                        0.49F, 0.51F, 0.50F, Math.max(1, domeAlpha / 2));
                crownNeckShell(out, pose, x, neckBottomY + 0.04D * plumeHeight, z, capY,
                        plumeRadius * 0.56D, radius * 0.48D, time * 0.81D + 1.2D, segments(frame),
                        0.72F, 0.62F, 0.49F, Math.max(1, domeAlpha / 3));
                mushroomCapShell(out, pose, x, capY, z, radius, 1.18D * scale,
                        time, segments(frame), 0.72F, 0.25F, 0.12F, domeAlpha);
                mushroomCapShell(out, pose, x, capY - 0.035D * scale, z, radius * 0.78D,
                        0.92D * scale, time * 0.73D + 1.4D, segments(frame),
                        0.96F, 0.53F, 0.24F, domeAlpha * 3 / 4);
                mushroomCapShell(out, pose, x, capY - 0.065D * scale, z, radius * 0.52D,
                        0.62D * scale, time * 1.17D + 2.8D, segments(frame),
                        1.0F, 0.82F, 0.55F, domeAlpha / 2);
                ringRibbon(out, pose, x, capY, z, radius, 0.20D * scale,
                        time * 0.008D, 0.88F, 0.34F, 0.14F, segments(frame), alpha);
            }
            case "core_bloom" -> {
                double envelope = Math.sin(Math.PI * progress);
                double radius = (0.55D + progress * 2.55D) * scale;
                int alpha = (int) (92.0D * envelope * frame.quality().glowIntensity());
                sphereShell(out, pose, x, y, z, radius,
                        1.0F, 0.92F, 0.72F, segments(frame), alpha);
                sphereShell(out, pose, x, y, z, radius * 0.68D,
                        0.55F, 0.82F, 1.0F, segments(frame), alpha * 3 / 4);
            }
            case "fireball" -> {
                double growth = progress * progress * (3.0D - 2.0D * progress);
                double radius = (1.15D + growth * 3.25D) * scale;
                int alpha = (int) (62.0D * (1.0D - progress) * frame.quality().glowIntensity());
                sphereShell(out, pose, x, y + 0.25D * scale, z, radius,
                        1.0F, 0.30F, 0.055F, segments(frame), alpha);
                sphereShell(out, pose, x, y + 0.25D * scale, z, radius * 0.72D,
                        1.0F, 0.78F, 0.24F, segments(frame), alpha * 3 / 4);
            }
            default -> { }
        }
    }

    /**
     * Procedural, animated smoke-column shell. Three independently drifting strata
     * overlap to form a continuous silhouette; this is a geometric approximation,
     * not a physically simulated or ray-marched volume.
     */
    private static void smokeShell(VertexConsumer out, PoseStack.Pose pose,
                                   double x, double y, double z, double height, double radius,
                                   double time, int segments,
                                   float red, float green, float blue, int alpha) {
        if (alpha <= 0 || height <= 0.0D || radius <= 0.0D) return;
        int verticalSteps = Math.max(6, segments / 8);
        for (int band = 0; band < verticalSteps; band++) {
            double v0 = (double) band / verticalSteps;
            double v1 = (double) (band + 1) / verticalSteps;
            double envelope0 = 0.52D + 0.48D * Math.sin(Math.PI * (0.08D + v0 * 0.82D));
            double envelope1 = 0.52D + 0.48D * Math.sin(Math.PI * (0.08D + v1 * 0.82D));
            double taper0 = 0.72D + v0 * 0.50D + 0.12D * Math.sin(v0 * 7.0D + time * 0.018D);
            double taper1 = 0.72D + v1 * 0.50D + 0.12D * Math.sin(v1 * 7.0D + time * 0.018D);
            for (int i = 0; i < segments; i++) {
                double a0 = Math.PI * 2.0D * i / segments;
                double a1 = Math.PI * 2.0D * (i + 1) / segments;
                double wobble00 = smokeTurbulence(a0, v0, time);
                double wobble01 = smokeTurbulence(a1, v0, time);
                double wobble10 = smokeTurbulence(a0, v1, time);
                double wobble11 = smokeTurbulence(a1, v1, time);
                double drift0 = Math.sin(time * 0.012D + v0 * 4.0D) * radius * 0.12D;
                double drift1 = Math.sin(time * 0.012D + v1 * 4.0D) * radius * 0.12D;
                double r00 = radius * taper0 * envelope0 * wobble00;
                double r01 = radius * taper0 * envelope0 * wobble01;
                double r10 = radius * taper1 * envelope1 * wobble10;
                double r11 = radius * taper1 * envelope1 * wobble11;
                int a00 = smokeAlpha(alpha, envelope0, smokeDensity(a0, v0, time));
                int a01 = smokeAlpha(alpha, envelope0, smokeDensity(a1, v0, time));
                int a11 = smokeAlpha(alpha, envelope1, smokeDensity(a1, v1, time));
                int a10 = smokeAlpha(alpha, envelope1, smokeDensity(a0, v1, time));
                vertex(out, pose, x + drift0 + Math.cos(a0) * r00, y + v0 * height, z + Math.sin(a0) * r00, red, green, blue, a00);
                vertex(out, pose, x + drift0 + Math.cos(a1) * r01, y + v0 * height, z + Math.sin(a1) * r01, red, green, blue, a01);
                vertex(out, pose, x + drift1 + Math.cos(a1) * r11, y + v1 * height, z + Math.sin(a1) * r11, red, green, blue, a11);
                vertex(out, pose, x + drift1 + Math.cos(a0) * r10, y + v1 * height, z + Math.sin(a0) * r10, red, green, blue, a10);
            }
        }
    }

    /**
     * Seamless multi-scale density modulation for the procedural smoke shell.
     * Integer angular frequencies keep the field continuous at the 0/2π seam.
     */
    private static double smokeDensity(double angle, double height, double time) {
        double broad = Math.sin(angle * 2.0D + height * 5.2D - time * 0.0045D);
        double medium = Math.sin(angle * 5.0D - height * 9.1D + time * 0.0032D);
        double fine = Math.sin(angle * 9.0D + height * 15.0D - time * 0.0021D);
        double billow = Math.sin(angle * 3.0D + height * 2.8D + time * 0.0017D);
        return clamp(0.72D + broad * 0.13D + medium * 0.075D
                + fine * 0.035D + billow * 0.045D, 0.38D, 1.0D);
    }

    private static int smokeAlpha(int baseAlpha, double envelope, double density) {
        return Math.max(0, Math.min(255,
                (int) Math.round(baseAlpha * (0.55D + 0.45D * envelope) * density)));
    }

    /** Progress is derived from the shared scene timeline, not the currently rendered phase. */
    private static double smokeColumnProgress(double sceneElapsedTicks) {
        double local = (sceneElapsedTicks - VfxClientSceneBootstrap.SMOKE_COLUMN_START_TICK)
                / VfxClientSceneBootstrap.SMOKE_COLUMN_DURATION_TICKS;
        return clamp(local, 0.0D, 1.0D);
    }

    private static double smoothstep(double value) {
        double t = clamp(value, 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t);
    }

    private static double smokeColumnHeight(double progress, double scale) {
        return (2.0D + smoothstep(progress) * 8.0D) * scale;
    }

    private static double smokeColumnBaseRadius(double progress, double scale) {
        return (0.48D + smoothstep(progress) * 0.95D) * scale;
    }

    /** Stable multi-frequency angular turbulence; deterministic for a scene time. */
    private static double smokeTurbulence(double angle, double height, double time) {
        return 1.0D
                + 0.105D * Math.sin(angle * 3.0D + time * 0.021D + height * 8.0D)
                + 0.048D * Math.sin(angle * 7.0D - time * 0.013D + height * 15.0D)
                + 0.026D * Math.sin(angle * 11.0D + time * 0.008D - height * 21.0D)
                + 0.014D * Math.sin(angle * 17.0D - time * 0.005D + height * 29.0D);
    }

    /**
     * Tapered, turbulent connector between the rising column and crown underside.
     * Its lower radius stays narrow while the upper radius flares into the cap,
     * reducing the visible seam between independently animated scene phases.
     */
    private static void crownNeckShell(VertexConsumer out, PoseStack.Pose pose,
                                       double x, double bottomY, double z, double topY,
                                       double bottomRadius, double topRadius, double time,
                                       int segments, float red, float green, float blue, int alpha) {
        double height = topY - bottomY;
        if (alpha <= 0 || height <= 0.01D || bottomRadius <= 0.0D || topRadius <= 0.0D) return;
        int verticalSteps = Math.max(8, segments / 6);
        for (int band = 0; band < verticalSteps; band++) {
            double v0 = (double) band / verticalSteps;
            double v1 = (double) (band + 1) / verticalSteps;
            double eased0 = v0 * v0 * (3.0D - 2.0D * v0);
            double eased1 = v1 * v1 * (3.0D - 2.0D * v1);
            double radius0 = bottomRadius + (topRadius - bottomRadius) * eased0;
            double radius1 = bottomRadius + (topRadius - bottomRadius) * eased1;
            double drift0x = Math.sin(time * 0.013D + v0 * 3.8D) * bottomRadius * 0.16D;
            double drift0z = Math.cos(time * 0.011D + v0 * 3.1D) * bottomRadius * 0.13D;
            double drift1x = Math.sin(time * 0.013D + v1 * 3.8D) * bottomRadius * 0.16D;
            double drift1z = Math.cos(time * 0.011D + v1 * 3.1D) * bottomRadius * 0.13D;
            for (int i = 0; i < segments; i++) {
                double a0 = Math.PI * 2.0D * i / segments;
                double a1 = Math.PI * 2.0D * (i + 1) / segments;
                double w00 = 1.0D + 0.075D * Math.sin(a0 * 4.0D + time * 0.017D + v0 * 5.0D)
                        + 0.035D * Math.sin(a0 * 7.0D - time * 0.009D);
                double w01 = 1.0D + 0.075D * Math.sin(a1 * 4.0D + time * 0.017D + v0 * 5.0D)
                        + 0.035D * Math.sin(a1 * 7.0D - time * 0.009D);
                double w10 = 1.0D + 0.075D * Math.sin(a0 * 4.0D + time * 0.017D + v1 * 5.0D)
                        + 0.035D * Math.sin(a0 * 7.0D - time * 0.009D);
                double w11 = 1.0D + 0.075D * Math.sin(a1 * 4.0D + time * 0.017D + v1 * 5.0D)
                        + 0.035D * Math.sin(a1 * 7.0D - time * 0.009D);
                int bandAlpha = Math.max(0, Math.min(255,
                        (int) Math.round(alpha * (0.72D + 0.28D * Math.sin(Math.PI * v0)))));
                vertex(out, pose, x + drift0x + Math.cos(a0) * radius0 * w00,
                        bottomY + v0 * height, z + drift0z + Math.sin(a0) * radius0 * w00,
                        red, green, blue, bandAlpha);
                vertex(out, pose, x + drift0x + Math.cos(a1) * radius0 * w01,
                        bottomY + v0 * height, z + drift0z + Math.sin(a1) * radius0 * w01,
                        red, green, blue, bandAlpha / 3);
                vertex(out, pose, x + drift1x + Math.cos(a1) * radius1 * w11,
                        bottomY + v1 * height, z + drift1z + Math.sin(a1) * radius1 * w11,
                        red, green, blue, bandAlpha / 3);
                vertex(out, pose, x + drift1x + Math.cos(a0) * radius1 * w10,
                        bottomY + v1 * height, z + drift1z + Math.sin(a0) * radius1 * w10,
                        red, green, blue, bandAlpha);
            }
        }
    }

    /**
     * Procedural domed crown surface. Radial bands create a coherent filled silhouette;
     * low-frequency lobes and travelling angular deformation keep the edge irregular
     * without frame-to-frame randomization. This remains a translucent mesh, not a
     * volumetric medium.
     */
    private static void mushroomCapShell(VertexConsumer out, PoseStack.Pose pose,
                                         double x, double baseY, double z,
                                         double radius, double domeHeight, double time,
                                         int segments, float red, float green, float blue, int alpha) {
        if (alpha <= 0 || radius <= 0.0D || domeHeight <= 0.0D) return;
        int radialSteps = Math.max(6, segments / 10);
        for (int band = 0; band < radialSteps; band++) {
            double r0 = (double) band / radialSteps;
            double r1 = (double) (band + 1) / radialSteps;
            for (int i = 0; i < segments; i++) {
                double a0 = Math.PI * 2.0D * i / segments;
                double a1 = Math.PI * 2.0D * (i + 1) / segments;
                double edgeFade = Math.max(0.0D, 1.0D - Math.pow(r1, 5.0D));
                int bandAlpha = Math.max(0, Math.min(255, (int) Math.round(alpha * edgeFade)));
                capVertex(out, pose, x, baseY, z, radius, domeHeight, r0, a0, time,
                        red, green, blue, bandAlpha);
                capVertex(out, pose, x, baseY, z, radius, domeHeight, r0, a1, time,
                        red, green, blue, bandAlpha);
                capVertex(out, pose, x, baseY, z, radius, domeHeight, r1, a1, time,
                        red, green, blue, bandAlpha);
                capVertex(out, pose, x, baseY, z, radius, domeHeight, r1, a0, time,
                        red, green, blue, bandAlpha);
            }
        }
    }

    private static void capVertex(VertexConsumer out, PoseStack.Pose pose,
                                   double x, double baseY, double z,
                                   double radius, double domeHeight,
                                   double radial, double angle, double time,
                                   float red, float green, float blue, int alpha) {
        double radialUnit = Math.min(0.999D, radial);
        double edgeWeight = radialUnit * radialUnit * Math.sqrt(radialUnit);
        double lobe = 1.0D + edgeWeight * (
                0.075D * Math.sin(angle * 5.0D + time * 0.012D)
                + 0.035D * Math.sin(angle * 9.0D - time * 0.008D + radial * 3.0D)
                + 0.022D * Math.sin(angle * 13.0D + time * 0.006D + radial * 8.0D)
                + 0.014D * Math.sin(angle * 19.0D - time * 0.004D + radial * 11.0D));
        double dome = Math.sqrt(Math.max(0.0D, 1.0D - radialUnit * radialUnit));

        // Broad, low-frequency folds travel across the crown instead of being
        // restricted to its silhouette. The radial envelope keeps the apex stable.
        double foldEnvelope = Math.sin(Math.PI * radialUnit);
        double broadFold = foldEnvelope * (
                0.042D * Math.sin(angle * 3.0D - time * 0.010D + radialUnit * 4.2D)
                + 0.019D * Math.sin(angle * 6.0D + time * 0.007D - radialUnit * 7.0D));
        double travellingFold = 0.035D * Math.sin(angle * 4.0D - time * 0.015D + radial * 5.0D)
                * radialUnit;

        // A curled, uneven rim breaks the perfect circular edge while remaining
        // continuous in time and bounded in amplitude.
        double rimEnvelope = smoothstep(clamp((radialUnit - 0.76D) / 0.24D, 0.0D, 1.0D));
        double rimWave = rimEnvelope * (
                0.032D * Math.sin(angle * 4.0D - time * 0.009D)
                + 0.014D * Math.sin(angle * 9.0D + time * 0.006D));
        double radialRidge = edgeWeight * 0.018D
                * Math.sin(angle * 7.0D - time * 0.011D + radialUnit * 10.0D);

        double localRadius = radius * radial * (lobe + radialRidge + rimWave * 0.45D);
        double px = x + Math.cos(angle) * localRadius;
        double pz = z + Math.sin(angle) * localRadius;
        double py = baseY + domeHeight * (
                dome * (1.0D + travellingFold + broadFold)
                        + rimWave * 0.34D);
        vertex(out, pose, px, py, pz, red, green, blue, alpha);
    }

    /** Emits a low-cost latitude/longitude shell with a soft equatorial opacity profile. */
    private static void sphereShell(VertexConsumer out, PoseStack.Pose pose,
                                    double x, double y, double z, double radius,
                                    float red, float green, float blue, int segments, int alpha) {
        if (alpha <= 0 || radius <= 0.0D) return;
        final int longitudeSegments = segments;
        final int latitudeSegments = Math.max(8, segments / 2);
        for (int lat = 0; lat < latitudeSegments; lat++) {
            double theta0 = Math.PI * lat / latitudeSegments;
            double theta1 = Math.PI * (lat + 1) / latitudeSegments;
            double band0 = Math.pow(Math.sin((theta0 + theta1) * 0.5D), 0.65D);
            int bandAlpha = Math.max(0, Math.min(255, (int) Math.round(alpha * band0)));
            for (int lon = 0; lon < longitudeSegments; lon++) {
                double phi0 = Math.PI * 2.0D * lon / longitudeSegments;
                double phi1 = Math.PI * 2.0D * (lon + 1) / longitudeSegments;
                sphereVertex(out, pose, x, y, z, radius, theta0, phi0,
                        red, green, blue, bandAlpha);
                sphereVertex(out, pose, x, y, z, radius, theta1, phi0,
                        red, green, blue, bandAlpha);
                sphereVertex(out, pose, x, y, z, radius, theta1, phi1,
                        red, green, blue, bandAlpha);
                sphereVertex(out, pose, x, y, z, radius, theta0, phi1,
                        red, green, blue, bandAlpha);
            }
        }
    }

    private static void sphereVertex(VertexConsumer out, PoseStack.Pose pose,
                                     double x, double y, double z, double radius,
                                     double theta, double phi,
                                     float red, float green, float blue, int alpha) {
        double sinTheta = Math.sin(theta);
        vertex(out, pose,
                x + radius * sinTheta * Math.cos(phi),
                y + radius * Math.cos(theta),
                z + radius * sinTheta * Math.sin(phi),
                red, green, blue, alpha);
    }

    /** Emits a filled annular ribbon as camera-independent world-space quads. */
    private static void ringRibbon(VertexConsumer out, PoseStack.Pose pose,
                                   double x, double y, double z, double radius,
                                   double width, double rotation,
                                   float red, float green, float blue, int segments, int alpha) {
        if (alpha <= 0 || radius <= 0.0D || width <= 0.0D) return;
        double inner = Math.max(0.0D, radius - width * 0.5D);
        double outer = radius + width * 0.5D;
        int innerAlpha = Math.min(255, alpha);
        int outerAlpha = Math.max(0, alpha / 5);
        for (int i = 0; i < segments; i++) {
            double a0 = rotation + Math.PI * 2.0D * i / segments;
            double a1 = rotation + Math.PI * 2.0D * (i + 1) / segments;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);
            vertex(out, pose, x + c0 * inner, y, z + s0 * inner,
                    red, green, blue, innerAlpha);
            vertex(out, pose, x + c0 * outer, y, z + s0 * outer,
                    red, green, blue, outerAlpha);
            vertex(out, pose, x + c1 * outer, y, z + s1 * outer,
                    red, green, blue, outerAlpha);
            vertex(out, pose, x + c1 * inner, y, z + s1 * inner,
                    red, green, blue, innerAlpha);
        }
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
                        time * 0.028D, 0.10F, 0.82F, 1.0F, segments(frame), alpha);
                ring(out, pose, x, y + 0.12D + progress * 0.65D, z, radius * 0.82D,
                        -time * 0.021D, 0.35F, 0.55F, 1.0F, segments(frame), alpha / 2);
            }
            case "shockwave" -> {
                double eased = progress * progress * (3.0D - 2.0D * progress);
                double radius = (0.6D + eased * 7.5D) * scale;
                ring(out, pose, x, y + 0.10D * scale, z, radius,
                        time * 0.012D, 0.96F, 0.99F, 1.0F, segments(frame), alpha);
                ring(out, pose, x, y + 0.22D * scale, z, radius * 0.91D,
                        -time * 0.009D, 1.0F, 0.30F, 0.08F, segments(frame), alpha * 3 / 4);
            }
            case "core_bloom" -> {
                double radius = (0.25D + progress * 2.25D) * scale;
                ring(out, pose, x, y, z, radius, time * 0.01D,
                        0.94F, 0.98F, 1.0F, segments(frame), alpha);
                ringVertical(out, pose, x, y, z, radius, time * 0.008D,
                        0.35F, 0.82F, 1.0F, segments(frame), alpha * 3 / 4, true);
                ringVertical(out, pose, x, y, z, radius, -time * 0.008D,
                        1.0F, 0.38F, 0.10F, segments(frame), alpha * 3 / 4, false);
            }
            case "crown" -> {
                double radius = (1.0D + progress * 2.0D) * scale;
                double crownY = y + (5.0D + progress) * scale;
                ring(out, pose, x, crownY, z, radius, time * 0.018D,
                        1.0F, 0.34F, 0.10F, segments(frame), alpha);
                ring(out, pose, x, crownY + 0.12D * scale, z, radius * 0.72D,
                        -time * 0.026D, 1.0F, 0.78F, 0.30F, segments(frame), alpha * 3 / 4);
            }
            case "mushroom_cap" -> {
                double growth = progress * progress * (3.0D - 2.0D * progress);
                double capY = y + (5.0D + growth * 3.2D) * scale;
                double radius = (0.9D + growth * 4.2D) * scale;
                ring(out, pose, x, capY, z, radius, time * 0.008D,
                        1.0F, 0.40F, 0.12F, segments(frame), alpha);
                ring(out, pose, x, capY - 0.20D * scale, z, radius * 0.82D,
                        -time * 0.006D, 0.95F, 0.82F, 0.58F, segments(frame), alpha / 2);
            }
            default -> { }
        }
    }

    private static void ring(VertexConsumer out, PoseStack.Pose pose,
                             double x, double y, double z, double radius,
                             double rotation, float red, float green, float blue, int segments, int alpha) {
        for (int i = 0; i < segments; i++) {
            double a0 = rotation + Math.PI * 2.0D * i / segments;
            double a1 = rotation + Math.PI * 2.0D * (i + 1) / segments;
            vertex(out, pose, x + Math.cos(a0) * radius, y, z + Math.sin(a0) * radius,
                    red, green, blue, alpha);
            vertex(out, pose, x + Math.cos(a1) * radius, y, z + Math.sin(a1) * radius,
                    red, green, blue, alpha);
        }
    }

    private static void ringVertical(VertexConsumer out, PoseStack.Pose pose,
                                     double x, double y, double z, double radius,
                                     double rotation, float red, float green, float blue,
                                     int segments, int alpha, boolean xyPlane) {
        for (int i = 0; i < segments; i++) {
            double a0 = rotation + Math.PI * 2.0D * i / segments;
            double a1 = rotation + Math.PI * 2.0D * (i + 1) / segments;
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

    /** Geometry tessellation follows quality while preserving the primary silhouette. */
    private static int segments(VfxClientSceneRunner.SceneFrame frame) {
        return switch (frame.quality()) {
            case LOW -> 24;
            case MEDIUM -> 40;
            case HIGH -> 64;
            case ULTRA -> 96;
        };
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
