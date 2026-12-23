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
    private static int remainingParticleBudget;
    private static double smoothedFrameTimeNs;
    private static double adaptiveBudgetScale = 1.0D;

    /**
     * Starts one client-tick emission budget shared by every active scene and phase.
     * A smoothed render-time signal gently reduces particle submissions during frame
     * pressure and restores them gradually after performance recovers.
     */
    public static void beginFrame(VfxQuality quality, long frameTimeNs) {
        if (quality == null) {
            remainingParticleBudget = 0;
            return;
        }

        if (frameTimeNs > 0L) {
            smoothedFrameTimeNs = smoothedFrameTimeNs == 0.0D
                    ? frameTimeNs
                    : smoothedFrameTimeNs * 0.88D + frameTimeNs * 0.12D;

            // Target a stable 60 FPS baseline. Degrade faster than we recover to
            // avoid oscillation when particle-heavy scenes approach the frame limit.
            if (smoothedFrameTimeNs > 22_000_000.0D) {
                adaptiveBudgetScale -= 0.06D;
            } else if (smoothedFrameTimeNs < 15_500_000.0D) {
                adaptiveBudgetScale += 0.015D;
            }
            adaptiveBudgetScale = Math.max(0.35D, Math.min(1.0D, adaptiveBudgetScale));
        }

        int qualityBudget = switch (quality) {
            case LOW -> 180;
            case MEDIUM -> 420;
            case HIGH -> 850;
            case ULTRA -> 1400;
        };
        remainingParticleBudget = Math.max(48,
                (int) Math.round(qualityBudget * adaptiveBudgetScale));
    }

    private static void spawn(Level level, ParticleOptions particle,
                              double x, double y, double z,
                              double vx, double vy, double vz) {
        if (remainingParticleBudget <= 0) return;
        remainingParticleBudget--;
        level.addParticle(particle, x, y, z, vx, vy, vz);
    }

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
        if (!level.dimension().location().toString().equals(frame.dimensionId())) return;
        if (minecraft.player == null || minecraft.player.distanceToSqr(frame.x(), frame.y(), frame.z()) > 96.0D * 96.0D) return;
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
        // Keep the spatial sample stable for the whole phase. Time-dependent geometry
        // is animated explicitly below; reseeding every tick made smoke shells and
        // particle clusters reshuffle, producing visible temporal flicker.
        RandomSource random = RandomSource.create(frame.deterministicSeed());

        switch (frame.phaseId()) {
            case "charge" -> renderCharge(level, x, y, z, progress, time, density, radiusScale, random);
            case "pulse" -> renderPulse(level, x, y, z, progress, time, density, radiusScale, random);
            case "spiral" -> renderSpiral(level, x, y, z, progress, time, density, radiusScale, random);
            case "crown" -> renderCrown(level, x, y, z, progress, time, density, radiusScale, random);
            case "core_bloom" -> renderCoreBloom(level, x, y, z, progress, density, radiusScale, random);
            case "shockwave" -> renderShockwave(level, x, y, z, progress, time, density, radiusScale);
            case "dust_wall" -> renderDustWall(level, x, y, z, progress, time, density, radiusScale, random);
            case "fireball" -> renderFireball(level, x, y, z, progress, time, density, radiusScale, random);
            case "mushroom_cap" -> renderMushroomCap(level, x, y, z, progress, time, density, radiusScale, random);
            case "smoke_column" -> renderSmokeColumn(level, x, y, z, progress, time, density, radiusScale, random);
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
            spawn(level, ParticleTypes.END_ROD,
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
            spawn(level, ParticleTypes.CLOUD, x, y + 0.1D, z,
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
            spawn(level, ParticleTypes.FLAME,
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
            spawn(level, ParticleTypes.CLOUD,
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
            spawn(level, particle, px, y, pz,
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
            spawn(level, particle,
                    x + Math.cos(angle) * localRadius,
                    centerY - height * 0.5D + t * height,
                    z + Math.sin(angle) * localRadius,
                    0.0D, 0.012D, 0.0D);
        }
    }


    /**
     * A layered, fictional detonation bloom: a hot inner shell surrounded by a
     * white-hot outer shell. Particles are client-only cosmetic elements.
     */
    private static void renderCoreBloom(Level level, double x, double y, double z,
                                         float progress, double density, double scale,
                                         RandomSource random) {
        double radius = (0.25D + progress * 2.25D) * scale;
        int samples = count(30, density);
        for (int i = 0; i < samples; i++) {
            double u = random.nextDouble() * 2.0D - 1.0D;
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double planar = Math.sqrt(Math.max(0.0D, 1.0D - u * u));
            double dx = Math.cos(angle) * planar;
            double dz = Math.sin(angle) * planar;
            double dy = u;
            double jitter = 0.82D + random.nextDouble() * 0.36D;
            double px = x + dx * radius * jitter;
            double py = y + dy * radius * jitter;
            double pz = z + dz * radius * jitter;
            double speed = (0.035D + progress * 0.075D) * scale;
            spawn(level, i % 3 == 0 ? WHITE : HOT, px, py, pz,
                    dx * speed, dy * speed, dz * speed);
        }
        if (progress < 0.42F) {
            spawn(level, ParticleTypes.FLASH, x, y, z, 0.0D, 0.0D, 0.0D);
        }
    }

    /**
     * A three-part pressure front: a broken leading rim, a hot inner edge,
     * and a lower diffuse skirt. Angular deformation is time-coherent, so
     * the silhouette rolls without reshuffling its sample points.
     */
    private static void renderShockwave(Level level, double x, double y, double z,
                                        float progress, double time, double density, double scale) {
        double eased = progress * progress * (3.0D - 2.0D * progress);
        double radius = (0.6D + eased * 7.5D) * scale;
        double reveal = smoothstep(0.0D, 0.10D, progress)
                * (1.0D - smoothstep(0.88D, 1.0D, progress));
        if (reveal <= 0.001D) return;

        int points = count(44, density * reveal);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            double broadRoll = Math.sin(angle * 5.0D + time * 0.010D) * 0.018D
                    + Math.sin(angle * 9.0D - time * 0.007D) * 0.009D;
            double fineBreakup = Math.sin(angle * 17.0D + time * 0.016D) * 0.006D;
            double nx = Math.cos(angle);
            double nz = Math.sin(angle);

            double leadingRadius = radius * (1.0D + broadRoll + fineBreakup);
            spawn(level, WHITE,
                    x + nx * leadingRadius, y + 0.10D * scale, z + nz * leadingRadius,
                    nx * 0.004D, 0.018D * reveal, nz * 0.004D);

            if ((i & 1) == 0) {
                double innerRadius = radius * (0.88D + broadRoll * 0.72D);
                spawn(level, HOT,
                        x + nx * innerRadius, y + 0.22D * scale, z + nz * innerRadius,
                        nx * 0.003D, 0.012D * reveal, nz * 0.003D);
            }

            if (i % 3 == 0) {
                double skirtRadius = radius * (0.72D + broadRoll);
                spawn(level, ParticleTypes.CLOUD,
                        x + nx * skirtRadius, y + 0.035D * scale, z + nz * skirtRadius,
                        nx * 0.010D, 0.010D * reveal, nz * 0.010D);
            }
        }
    }


    /**
     * A rising annular dust curtain follows the pressure ring, adding volume
     * and scale without changing the world or applying gameplay forces.
     */
    private static void renderDustWall(Level level, double x, double y, double z,
                                       float progress, double time, double density, double scale,
                                       RandomSource random) {
        double eased = progress * progress * (3.0D - 2.0D * progress);
        double radius = (0.8D + eased * 6.8D) * scale;
        int around = count(26, density);
        int verticalBands = density >= 1.0D ? 3 : 2;
        for (int band = 0; band < verticalBands; band++) {
            double bandHeight = (0.16D + band * 0.48D) * scale;
            double bandRadius = radius * (1.0D - band * 0.025D);
            for (int i = 0; i < around; i++) {
                double angle = Math.PI * 2.0D * i / around + time * (0.006D + band * 0.002D);
                double jitter = 0.92D + random.nextDouble() * 0.16D;
                double px = x + Math.cos(angle) * bandRadius * jitter;
                double pz = z + Math.sin(angle) * bandRadius * jitter;
                ParticleOptions particle = band == 0 ? ParticleTypes.CLOUD
                        : (i % 4 == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.LARGE_SMOKE);
                spawn(level, particle, px, y + bandHeight, pz,
                        Math.cos(angle) * 0.014D, 0.012D + band * 0.006D,
                        Math.sin(angle) * 0.014D);
            }
        }
    }

    /** Dense spherical fire shell with upward-biased sparks and a turbulent edge. */
    private static void renderFireball(Level level, double x, double y, double z,
                                       float progress, double time, double density, double scale,
                                       RandomSource random) {
        // Let the hot shell contract and lose particle density near the end of its
        // phase. Without an envelope, the fireball kept a bright, full-density edge
        // right up to the hand-off to the smoke-column layer.
        double fade = 1.0D - smoothstep(0.76D, 1.0D, progress);
        if (fade <= 0.001D) return;
        double radius = (0.45D + Math.sin(progress * Math.PI * 0.72D) * 2.65D)
                * scale * (0.35D + fade * 0.65D);
        int samples = count(34, density * fade);
        for (int i = 0; i < samples; i++) {
            double u = random.nextDouble() * 2.0D - 1.0D;
            double angle = random.nextDouble() * Math.PI * 2.0D + time * 0.012D;
            double planar = Math.sqrt(Math.max(0.0D, 1.0D - u * u));
            double dx = Math.cos(angle) * planar;
            double dz = Math.sin(angle) * planar;
            double dy = u;
            double wobble = 0.88D + random.nextDouble() * 0.24D;
            double px = x + dx * radius * wobble;
            double py = y + dy * radius * wobble;
            double pz = z + dz * radius * wobble;
            double lift = (0.018D + random.nextDouble() * 0.045D) * scale;
            spawn(level, i % 4 == 0 ? ParticleTypes.FLAME : HOT,
                    px, py, pz, dx * 0.025D, lift + Math.max(0.0D, dy) * 0.025D, dz * 0.025D);
            if (i % 3 == 0) {
                spawn(level, ParticleTypes.LARGE_SMOKE, px, py + 0.12D * scale, pz,
                        dx * 0.012D, 0.025D * scale, dz * 0.012D);
            }
        }
    }

    /**
     * Three deterministic strata shape the crown: a dense underside, a broad body,
     * and a diffuse outer edge. This remains a particle fallback, not volumetric rendering.
     */
    private static void renderMushroomCap(Level level, double x, double y, double z,
                                          float progress, double time, double density, double scale,
                                          RandomSource random) {
        double growth = progress * progress * (3.0D - 2.0D * progress);
        double capY = y + (5.0D + growth * 3.2D) * scale;
        double radius = (0.9D + growth * 4.2D) * scale;
        // A shallow dome above the rim gives the cap a continuous upper mass;
        // the lower cloud ring remains the darker, flatter underside.
        double domeHeight = (0.55D + growth * 1.35D) * scale;
        int points = count(42, density);
        ring(level, HOT, x, capY, z, radius, points, time * 0.008D, 0.008D);
        ring(level, ParticleTypes.CLOUD, x, capY - 0.22D * scale, z,
                radius * 0.82D, count(28, density), -time * 0.006D, 0.012D);

        int samples = count(24, density);
        for (int i = 0; i < samples; i++) {
            double angle = (Math.PI * 2.0D * i / samples)
                    + (random.nextDouble() - 0.5D) * 0.42D;
            double radialUnit = Math.sqrt(random.nextDouble());
            double lobe = 1.0D + 0.075D * Math.sin(angle * 5.0D + time * 0.012D)
                    + 0.035D * Math.sin(angle * 9.0D - time * 0.019D);
            double radial = radialUnit * radius * lobe;
            double edge = 1.0D - radialUnit;
            double verticalNoise = (random.nextDouble() - 0.5D) * scale;
            double domeProfile = Math.sqrt(Math.max(0.0D, 1.0D - radialUnit * radialUnit));
            // The center rises into a rounded crown while the rim stays thin.
            // Low-frequency lobes break the perfect sphere without random flicker.
            double lobeLift = 0.08D * scale
                    * Math.sin(angle * 5.0D + time * 0.010D) * radialUnit;
            double px = x + Math.cos(angle) * radial;
            double pz = z + Math.sin(angle) * radial;
            double py = capY + domeProfile * domeHeight + lobeLift
                    + verticalNoise * (0.12D + edge * 0.48D);

            // Mid-body puffs establish the silhouette; outer ash softens its edge.
            spawn(level, ParticleTypes.LARGE_SMOKE, px, py, pz,
                    Math.cos(angle) * 0.010D, 0.014D + edge * 0.009D,
                    Math.sin(angle) * 0.010D);
            if ((i & 1) == 0) {
                double outerRadius = radial + (0.12D + edge * 0.28D) * scale;
                double outerAngle = angle + Math.sin(time * 0.018D + i) * 0.08D;
                spawn(level, ParticleTypes.WHITE_ASH,
                        x + Math.cos(outerAngle) * outerRadius,
                        py + (random.nextDouble() - 0.5D) * 0.35D * scale,
                        z + Math.sin(outerAngle) * outerRadius,
                        Math.cos(outerAngle) * 0.006D, 0.018D,
                        Math.sin(outerAngle) * 0.006D);
            }
        }
    }

    /**
     * A coherent three-stratum fallback column. Each stratum has its own radius,
     * drift and lift so the stem reads as layered smoke rather than one particle helix.
     */
    private static void renderSmokeColumn(Level level, double x, double y, double z,
                                          float progress, double time, double density, double scale,
                                          RandomSource random) {
        double height = (2.0D + progress * 8.0D) * scale;
        double radius = (0.48D + progress * 0.95D) * scale;
        int samples = count(18, density);
        for (int i = 0; i < samples; i++) {
            double t = (i + random.nextDouble() * 0.35D) / samples;
            double baseAngle = t * Math.PI * 5.0D + random.nextDouble() * 0.55D;
            double rise = y + t * height;
            double turbulence = Math.sin(time * 0.026D + t * 8.0D)
                    + 0.45D * Math.sin(time * 0.041D - t * 13.0D);

            for (int layer = 0; layer < 3; layer++) {
                double layerRadius = switch (layer) {
                    case 0 -> radius * 0.34D;
                    case 1 -> radius * (0.58D + t * 0.18D);
                    default -> radius * (0.88D + t * 0.20D);
                };
                double angle = baseAngle + time * (0.022D - layer * 0.004D)
                        + turbulence * (0.08D + layer * 0.035D);
                double localRadius = layerRadius
                        * (0.88D + 0.12D * Math.sin(time * 0.019D + t * 17.0D + layer));
                double px = x + Math.cos(angle) * localRadius;
                double pz = z + Math.sin(angle) * localRadius;
                double lift = 0.018D + t * 0.018D - layer * 0.002D;
                ParticleOptions particle = switch (layer) {
                    case 0 -> ParticleTypes.LARGE_SMOKE;
                    case 1 -> ParticleTypes.CLOUD;
                    default -> ParticleTypes.WHITE_ASH;
                };
                spawn(level, particle, px, rise, pz,
                        Math.cos(angle + 0.65D) * (0.004D + layer * 0.002D),
                        lift,
                        Math.sin(angle + 0.65D) * (0.004D + layer * 0.002D));
            }
        }
    }

    private static double smoothstep(double edge0, double edge1, double value) {
        double t = Math.max(0.0D, Math.min(1.0D, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0D - 2.0D * t);
    }

    private static int count(int base, double density) {
        return Math.max(1, Math.min(48, (int) Math.round(base * density)));
    }
}
