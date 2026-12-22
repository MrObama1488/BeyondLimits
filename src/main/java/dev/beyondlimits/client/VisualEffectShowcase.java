package dev.beyondlimits.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3f;

/** A fictional cosmetic particle showcase. It never damages blocks or entities. */
public final class VisualEffectShowcase {
    private static final DustParticleOptions ICE_DUST =
            new DustParticleOptions(new Vector3f(0.18F, 0.78F, 1.0F), 1.35F);
    private static final DustParticleOptions HOT_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.42F, 0.12F), 1.6F);
    private static final DustParticleOptions WHITE_DUST =
            new DustParticleOptions(new Vector3f(0.92F, 0.98F, 1.0F), 1.1F);

    private VisualEffectShowcase() {}

    public static void play(ServerLevel level, BlockPos consolePos, int profile) {
        int quality = Math.max(0, Math.min(2, profile));
        double x = consolePos.getX() + 0.5;
        double y = consolePos.getY() + 1.2;
        double z = consolePos.getZ() + 0.5;
        int points = quality == 2 ? 104 : quality == 1 ? 64 : 32;
        double scale = quality == 2 ? 2.25 : quality == 1 ? 1.55 : 1.0;

        // Bright core and layered volumetric-looking particle clouds.
        level.sendParticles(ParticleTypes.FLASH, x, y + 0.4, z, 1, 0, 0, 0, 0);
        burst(level, ParticleTypes.CLOUD, x, y, z, quality == 2 ? 110 : quality == 1 ? 62 : 28,
                0.8 * scale, 0.38 * scale, 0.8 * scale, 0.04);
        burst(level, ParticleTypes.FLAME, x, y + 0.2, z, quality == 2 ? 88 : quality == 1 ? 48 : 20,
                0.58 * scale, 0.72 * scale, 0.58 * scale, 0.08);
        burst(level, ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.35, z,
                quality == 2 ? 56 : quality == 1 ? 30 : 12,
                0.38 * scale, 0.9 * scale, 0.38 * scale, 0.05);
        burst(level, ParticleTypes.LARGE_SMOKE, x, y + 0.8, z,
                quality == 2 ? 72 : quality == 1 ? 38 : 16,
                0.5 * scale, 1.0 * scale, 0.5 * scale, 0.03);

        // Three differently colored expanding-looking rings form a layered halo.
        ring(level, ParticleTypes.ELECTRIC_SPARK, x, y + 0.15, z, 1.45 * scale, points);
        ring(level, ICE_DUST, x, y + 0.45 * scale, z, 1.05 * scale, points);
        ring(level, WHITE_DUST, x, y + 0.75 * scale, z, 0.72 * scale, points / 2);
        ring(level, ParticleTypes.END_ROD, x, y + 0.65 * scale, z, 0.9 * scale, points / 2);
        ring(level, ParticleTypes.CLOUD, x, y - 0.35, z, 1.95 * scale, points);
        ring(level, HOT_DUST, x, y - 0.15, z, 1.65 * scale, points / 2);

        // Rising columns add vertical structure and a sense of scale.
        int columns = quality == 2 ? 16 : quality == 1 ? 10 : 6;
        for (int i = 0; i < columns; i++) {
            double angle = (Math.PI * 2.0 * i) / columns;
            double offsetX = Math.cos(angle) * 0.78 * scale;
            double offsetZ = Math.sin(angle) * 0.78 * scale;
            burst(level, ParticleTypes.LARGE_SMOKE, x + offsetX, y + 0.7, z + offsetZ,
                    quality == 2 ? 6 : 3, 0.12, 0.5, 0.12, 0.02);
            burst(level, ParticleTypes.END_ROD, x + offsetX, y + 0.15, z + offsetZ,
                    quality == 2 ? 4 : 2, 0.08, 0.25, 0.08, 0.03);
            burst(level, ICE_DUST, x + offsetX, y + 0.3, z + offsetZ,
                    quality == 2 ? 3 : 1, 0.06, 0.18, 0.06, 0.02);
        }
    }

    private static void ring(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                             double radius, int points) {
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0 * i) / points;
            level.sendParticles(particle, x + Math.cos(angle) * radius, y,
                    z + Math.sin(angle) * radius, 1, 0.015, 0.025, 0.015, 0.018);
        }
    }

    private static void burst(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                              int count, double spreadX, double spreadY, double spreadZ, double speed) {
        level.sendParticles(particle, x, y, z, count, spreadX, spreadY, spreadZ, speed);
    }
}
