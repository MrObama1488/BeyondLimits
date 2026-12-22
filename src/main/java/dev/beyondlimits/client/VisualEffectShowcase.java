package dev.beyondlimits.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;

/** A fictional cosmetic particle showcase. It never damages blocks or entities. */
public final class VisualEffectShowcase {
    private VisualEffectShowcase() {}

    public static void play(ServerLevel level, BlockPos consolePos, int profile) {
        int quality = Math.max(0, Math.min(2, profile));
        double x = consolePos.getX() + 0.5;
        double y = consolePos.getY() + 1.2;
        double z = consolePos.getZ() + 0.5;
        int points = quality == 2 ? 88 : quality == 1 ? 52 : 28;
        double scale = quality == 2 ? 2.0 : quality == 1 ? 1.45 : 1.0;

        level.sendParticles(ParticleTypes.FLASH, x, y + 0.4, z, 1, 0, 0, 0, 0);
        burst(level, ParticleTypes.CLOUD, x, y, z, quality == 2 ? 90 : quality == 1 ? 52 : 26,
                0.75 * scale, 0.35 * scale, 0.75 * scale, 0.035);
        burst(level, ParticleTypes.FLAME, x, y + 0.2, z, quality == 2 ? 70 : quality == 1 ? 40 : 20,
                0.55 * scale, 0.65 * scale, 0.55 * scale, 0.075);
        burst(level, ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.35, z,
                quality == 2 ? 44 : quality == 1 ? 24 : 12,
                0.35 * scale, 0.8 * scale, 0.35 * scale, 0.045);
        burst(level, ParticleTypes.LARGE_SMOKE, x, y + 0.8, z,
                quality == 2 ? 54 : quality == 1 ? 30 : 14,
                0.45 * scale, 0.9 * scale, 0.45 * scale, 0.025);

        ring(level, ParticleTypes.ELECTRIC_SPARK, x, y + 0.15, z, 1.35 * scale, points);
        ring(level, ParticleTypes.END_ROD, x, y + 0.65 * scale, z, 0.9 * scale, points / 2);
        ring(level, ParticleTypes.CLOUD, x, y - 0.35, z, 1.8 * scale, points);

        int columns = quality == 2 ? 12 : quality == 1 ? 8 : 5;
        for (int i = 0; i < columns; i++) {
            double angle = (Math.PI * 2.0 * i) / columns;
            double offsetX = Math.cos(angle) * 0.7 * scale;
            double offsetZ = Math.sin(angle) * 0.7 * scale;
            burst(level, ParticleTypes.LARGE_SMOKE, x + offsetX, y + 0.7, z + offsetZ,
                    quality == 2 ? 5 : 3, 0.12, 0.45, 0.12, 0.018);
            burst(level, ParticleTypes.END_ROD, x + offsetX, y + 0.15, z + offsetZ,
                    quality == 2 ? 3 : 2, 0.08, 0.22, 0.08, 0.025);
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
