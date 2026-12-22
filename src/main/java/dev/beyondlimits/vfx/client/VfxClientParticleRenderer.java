package dev.beyondlimits.vfx.client;

import dev.beyondlimits.vfx.config.VfxQuality;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * Lightweight client renderer for the built-in showcase phases.
 *
 * Geometry is deterministic per scene/phase/tick. The renderer only creates cosmetic
 * particles and never changes blocks, entities, lighting or gameplay state.
 */
public final class VfxClientParticleRenderer {
    private static final DustParticleOptions CYAN =
            new DustParticleOptions(new Vector3f(0.10F, 0.78F, 1.0F), 1.35F);
    private static final DustParticleOptions BLUE =
            new DustParticleOptions(new Vector3f(0.16F, 0.34F, 1.0F), 1.15F);
    private static final DustParticleOptions HOT =
            new DustParticleOptions(new Vector3f(1.0F, 0.24F, 0.045F), 1.45F);
    private static final DustParticleOptions WHITE =
            new DustParticleOptions(new Vector3f(0.94F, 0.98F, 1.0F), 1.25F);

    private VfxClientParticleRenderer() {}

    public static void render(Minecraft minecraft, VfxClientSceneRunner.SceneFrame frame) {
        if (minecraft == null || minecraft.level == null || frame == null) return;
        Level level = minecraft.level;
        VfxQuality quality = frame.quality();
        double profileScale = frame.sceneId().endsWith("_2") ? 1.35D
                : frame.sceneId().endsWith("_0") ? 0.82D : 1.0D;
        double density = quality.particleDensity() * profileScale;
        double radiusScale = quality.visualRadius() * profileScale;
        double x = frame.x();
        double y = frame.y() + 1.0D;
        double z = frame.z();
        float progress = frame.progress();
        double time = frame.elapsedTicks();
        RandomSource random = RandomSource.create(
                frame.deterministicSeed() ^ ((long) frame.elapsedTicks() * 0x9E3779B97F4A7C15L));

        switch (frame.phaseId()) {
            case "charge" -> renderCharge(level, x, y, z, progress, time, density, radiusScale, random);
            case "pulse" -> renderPulse(level, x, y, z, progress, time, density, radiusScale, random);
            case "spiral" -> renderSpiral(level, x, y, z, progress, time, density, radiusScale, random);
            case "crown" -> renderCrown(level, x, y, z, progress, time, density, radiusScale, random);
            default -> { }
        }
    }

    private static void renderCharge(Level level, double x, double y, double z,
                                     float progress, double time, double density, double scale,
                                     RandomSource random) {
        double radius = (1.45D - progress * 0.85D) * scale;
        ring(level, CYAN, x, y + 0.35D, z, radius, count(22, density), time * 0.035D, 0.012D);
        helix(level, BLUE, x, y + 0.35D, z, radius * 0.72D,
                1.2D * scale, count(16, density), -time * 0.055D);
        if (random.nextFloat() < 0.32F * (float) Math.min(1.0D, density)) {
            level.addParticle(ParticleTypes.END_ROD,
                    x + random.nextGaussian() * 0.22D,
                    y + random.nextDouble() * 0.8D,
                    z + random.nextGaussian() * 0.22D,
                    0.0D, 0.025D, 0.0D);
        }
    }

    private static void renderPulse(Level level, double x, double y, double z,
                                    float progress, double time, double density, double scale,
                                    RandomSource random) {
        double radius = (0.65D + progress * 5.0D) * scale;
        int points = count(30, density);
        ring(level, ParticleTypes.ELECTRIC_SPARK, x, y + progress * 0.65D, z,
                radius, points, time * 0.028D, 0.018D);
        ring(level, CYAN, x, y + 0.12D + progress * 0.65D, z,
                radius * 0.82D, Math.max(8, points / 2), -time * 0.021D, 0.008D);
        if (random.nextFloat() < 0.45F * (float) Math.min(1.0D, density)) {
            level.addParticle(ParticleTypes.CLOUD, x, y + 0.1D, z,
                    (random.nextDouble() - 0.5D) * 0.12D,
                    0.025D,
                    (random.nextDouble() - 0.5D) * 0.12D);
        }
    }

    private static void renderSpiral(Level level, double x, double y, double z,
                                     float progress, double time, double density, double scale,
                                     RandomSource random) {
        double height = (1.0D + progress * 5.8D) * scale;
        double radius = (0.42D + Math.sin(progress * Math.PI) * 0.22D) * scale;
        int points = count(24, density);
        helix(level, HOT, x, y + height * 0.5D, z, radius, height, points, time * 0.062D);
        helix(level, CYAN, x, y + height * 0.5D, z, radius * 0.66D,
                height * 0.88D, Math.max(8, points * 2 / 3), -time * 0.048D);
        if (random.nextFloat() < 0.55F * (float) Math.min(1.0D, density)) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            level.addParticle(ParticleTypes.FLAME,
                    x + Math.cos(angle) * radius,
                    y + random.nextDouble() * height,
                    z + Math.sin(angle) * radius,
                    0.0D, 0.035D, 0.0D);
        }
    }

    private static void renderCrown(Level level, double x, double y, double z,
                                    float progress, double time, double density, double scale,
                                    RandomSource random) {
        double radius = (1.0D + progress * 2.0D) * scale;
        int points = count(28, density);
        ring(level, HOT, x, y + (5.0D + progress) * scale, z,
                radius, points, time * 0.018D, 0.01D);
        ring(level, WHITE, x, y + (5.12D + progress) * scale, z,
                radius * 0.72D, Math.max(8, points / 2), -time * 0.026D, 0.006D);
        if (random.nextFloat() < 0.65F * (float) Math.min(1.0D, density)) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double spread = radius * (0.45D + random.nextDouble() * 0.4D);
            level.addParticle(ParticleTypes.CLOUD,
                    x + Math.cos(angle) * spread,
                    y + (4.8D + random.nextDouble() * 1.8D) * scale,
                    z + Math.sin(angle) * spread,
                    Math.cos(angle) * 0.012D, 0.018D, Math.sin(angle) * 0.012D);
        }
    }

    private static void ring(Level level, ParticleOptions particle,
                             double x, double y, double z, double radius,
                             int points, double rotation, double verticalVelocity) {
        for (int i = 0; i < points; i++) {
            double angle = rotation + Math.PI * 2.0D * i / points;
            double px = x + Math.cos(angle) * radius;
            double pz = z + Math.sin(angle) * radius;
            level.addParticle(particle, px, y, pz,
                    Math.cos(angle) * 0.003D, verticalVelocity,
                    Math.sin(angle) * 0.003D);
        }
    }

    private static void helix(Level level, ParticleOptions particle,
                              double x, double centerY, double z, double radius,
                              double height, int points, double rotation) {
        for (int i = 0; i < points; i++) {
            double t = i / (double) points;
            double angle = rotation + t * Math.PI * 6.0D;
            double localRadius = radius * (0.78D + 0.22D * Math.sin(t * Math.PI));
            level.addParticle(particle,
                    x + Math.cos(angle) * localRadius,
                    centerY - height * 0.5D + t * height,
                    z + Math.sin(angle) * localRadius,
                    0.0D, 0.012D, 0.0D);
        }
    }

    private static int count(int base, double density) {
        return Math.max(8, Math.min(48, (int) Math.round(base * density)));
    }
}
