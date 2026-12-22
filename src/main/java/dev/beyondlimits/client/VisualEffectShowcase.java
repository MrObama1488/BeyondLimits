package dev.beyondlimits.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** A fictional, cosmetic particle sequence. It never damages blocks or entities. */
public final class VisualEffectShowcase {
    private static final int MAX_SCENES = 6;
    private static final int DURATION = 44;
    private static final List<Scene> SCENES = new ArrayList<>();

    private static final DustParticleOptions ICE_DUST =
            new DustParticleOptions(new Vector3f(0.18F, 0.78F, 1.0F), 1.35F);
    private static final DustParticleOptions HOT_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.42F, 0.12F), 1.6F);
    private static final DustParticleOptions WHITE_DUST =
            new DustParticleOptions(new Vector3f(0.92F, 0.98F, 1.0F), 1.1F);

    private VisualEffectShowcase() {}

    /** Queues a scene; actual particles are emitted over subsequent server ticks. */
    public static void play(ServerLevel level, BlockPos consolePos, int profile) {
        BlockPos origin = consolePos.immutable();
        SCENES.removeIf(scene -> scene.dimension.equals(level.dimension()) && scene.origin.equals(origin));
        if (SCENES.size() >= MAX_SCENES) {
            SCENES.remove(0);
        }
        SCENES.add(new Scene(level.dimension(), origin, Math.max(0, Math.min(2, profile))));
    }

    /** Called once per server tick by VisualEffectTicker. */
    public static void tick(MinecraftServer server) {
        Iterator<Scene> iterator = SCENES.iterator();
        while (iterator.hasNext()) {
            Scene scene = iterator.next();
            ServerLevel level = server.getLevel(scene.dimension);
            if (level == null || !level.hasChunkAt(scene.origin)
                    || !level.getBlockState(scene.origin).is(dev.beyondlimits.registry.ModBlocks.EFFECT_CONSOLE.get())) {
                iterator.remove();
                continue;
            }

            renderFrame(level, scene);
            scene.age++;
            if (scene.age >= DURATION) {
                iterator.remove();
            }
        }
    }

    private static void renderFrame(ServerLevel level, Scene scene) {
        int age = scene.age;
        double scale = scene.profile == 2 ? 2.25 : scene.profile == 1 ? 1.55 : 1.0;
        int detail = scene.profile == 2 ? 88 : scene.profile == 1 ? 56 : 32;
        double x = scene.origin.getX() + 0.5;
        double baseY = scene.origin.getY() + 1.2;
        double z = scene.origin.getZ() + 0.5;

        // Phase 1: a restrained charge-up, then a short bright core pulse.
        if (age < 9) {
            double pulse = 0.55 + age * 0.075;
            ring(level, ICE_DUST, x, baseY + 0.25, z, pulse * scale, detail / 2);
            if (age % 3 == 0) {
                burst(level, ParticleTypes.END_ROD, x, baseY + 0.25, z,
                        5 + scene.profile * 4, 0.22 * scale, 0.28 * scale, 0.22 * scale, 0.035);
            }
            if (age == 7) {
                level.sendParticles(ParticleTypes.FLASH, x, baseY + 0.45, z, 1, 0, 0, 0, 0);
                burst(level, WHITE_DUST, x, baseY + 0.4, z, 36 + scene.profile * 24,
                        0.45 * scale, 0.4 * scale, 0.45 * scale, 0.055);
            }
        }

        // Phase 2: several expanding, layered rings.
        if (age >= 7 && age <= 31 && age % 2 == 0) {
            double progress = (age - 7) / 24.0;
            double radius = (0.65 + progress * 3.2) * scale;
            double lift = baseY + 0.12 + progress * 0.55;
            ring(level, ParticleTypes.ELECTRIC_SPARK, x, lift, z, radius, detail);
            ring(level, ICE_DUST, x, lift + 0.18 * scale, z, radius * 0.78, detail / 2);
            ring(level, HOT_DUST, x, lift - 0.18 * scale, z, radius * 0.58, detail / 2);
        }

        // Phase 3: rising smoke and warm embers form a tall, soft-edged plume.
        if (age >= 10 && age <= 39) {
            int columns = scene.profile == 2 ? 14 : scene.profile == 1 ? 9 : 6;
            double rise = (age - 10) * 0.105 * scale;
            for (int i = 0; i < columns; i++) {
                double angle = (Math.PI * 2.0 * i / columns) + age * 0.035;
                double radius = (0.55 + (age % 8) * 0.045) * scale;
                double px = x + Math.cos(angle) * radius;
                double pz = z + Math.sin(angle) * radius;
                if (age % 2 == 0) {
                    burst(level, ParticleTypes.LARGE_SMOKE, px, baseY + rise, pz,
                            2 + scene.profile, 0.10 * scale, 0.22 * scale, 0.10 * scale, 0.012);
                }
                if (age % 3 == 0) {
                    burst(level, ParticleTypes.FLAME, px, baseY + rise * 0.72, pz,
                            1 + scene.profile, 0.07 * scale, 0.16 * scale, 0.07 * scale, 0.018);
                    burst(level, HOT_DUST, px, baseY + rise * 0.55, pz,
                            1, 0.04, 0.08, 0.04, 0.012);
                }
            }
        }

        // Phase 4: a final drifting cloud and fading sparks.
        if (age >= 32 && age < DURATION) {
            double fade = (DURATION - age) / 12.0;
            if (age % 2 == 0) {
                burst(level, ParticleTypes.CLOUD, x, baseY + 1.0 * scale, z,
                        4 + scene.profile * 3, 0.55 * scale * fade, 0.25 * scale,
                        0.55 * scale * fade, 0.012);
                burst(level, ParticleTypes.SMOKE, x, baseY + 1.25 * scale, z,
                        5 + scene.profile * 3, 0.42 * scale * fade, 0.35 * scale,
                        0.42 * scale * fade, 0.008);
            }
            if (age % 3 == 0) {
                ring(level, WHITE_DUST, x, baseY + 0.4 * scale, z,
                        (0.5 + fade) * scale, Math.max(12, detail / 4));
            }
        }
    }

    private static void ring(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                             double radius, int points) {
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0 * i) / points;
            level.sendParticles(particle, x + Math.cos(angle) * radius, y,
                    z + Math.sin(angle) * radius, 1, 0.012, 0.018, 0.012, 0.012);
        }
    }

    private static void burst(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                              int count, double spreadX, double spreadY, double spreadZ, double speed) {
        level.sendParticles(particle, x, y, z, count, spreadX, spreadY, spreadZ, speed);
    }

    private static final class Scene {
        private final ResourceKey<Level> dimension;
        private final BlockPos origin;
        private final int profile;
        private int age;

        private Scene(ResourceKey<Level> dimension, BlockPos origin, int profile) {
            this.dimension = dimension;
            this.origin = origin;
            this.profile = profile;
        }
    }
}
