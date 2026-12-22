package dev.beyondlimits.client;

import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.network.CameraShakePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * A fictional, cosmetic particle sequence.
 * It is purely visual: it never damages blocks or entities.
 */
public final class VisualEffectShowcase {
    private static final int MAX_SCENES = 4;
    private static final int DURATION = 72;
    private static final int MAX_PARTICLE_PACKETS_PER_SCENE_TICK = 180;
    private static final List<Scene> SCENES = new ArrayList<>();

    private static final DustParticleOptions CYAN =
            new DustParticleOptions(new Vector3f(0.12F, 0.78F, 1.0F), 1.45F);
    private static final DustParticleOptions BLUE =
            new DustParticleOptions(new Vector3f(0.18F, 0.38F, 1.0F), 1.2F);
    private static final DustParticleOptions HOT =
            new DustParticleOptions(new Vector3f(1.0F, 0.28F, 0.055F), 1.8F);
    private static final DustParticleOptions GOLD =
            new DustParticleOptions(new Vector3f(1.0F, 0.72F, 0.18F), 1.25F);
    private static final DustParticleOptions WHITE =
            new DustParticleOptions(new Vector3f(0.96F, 0.99F, 1.0F), 1.35F);

    private VisualEffectShowcase() {}

    /** Queues a scene; particles are emitted over subsequent server ticks. */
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
                    || !level.getBlockState(scene.origin).is(ModBlocks.EFFECT_CONSOLE.get())) {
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
        scene.remainingParticlePackets = MAX_PARTICLE_PACKETS_PER_SCENE_TICK;
        double scale = scene.profile == 2 ? 2.45 : scene.profile == 1 ? 1.65 : 1.0;
        int detail = scene.profile == 2 ? 112 : scene.profile == 1 ? 72 : 40;
        double x = scene.origin.getX() + 0.5;
        double y = scene.origin.getY() + 1.15;
        double z = scene.origin.getZ() + 0.5;

        // Phase A — energy gathers into a rotating, layered core.
        if (age < 14) {
            double progress = age / 13.0;
            double radius = (1.45 - progress * 0.9) * scale;
            helix(level, scene, CYAN, x, y + 0.45 * scale, z, radius,
                    1.1 * scale, age, detail / 2);
            ring(level, scene, BLUE, x, y + 0.12 * scale, z,
                    (0.55 + progress * 0.45) * scale, detail / 2, age * 0.08);
            if (age % 3 == 0) {
                burst(level, scene, ParticleTypes.END_ROD, x, y + 0.45 * scale, z,
                        8 + scene.profile * 5, 0.18 * scale, 0.22 * scale,
                        0.18 * scale, 0.025);
            }
            if (age == 12) {
                emit(level, scene, ParticleTypes.FLASH, x, y + 0.5 * scale, z, 1, 0, 0, 0, 0);
                sphere(level, scene, WHITE, x, y + 0.5 * scale, z, 0.75 * scale, detail);
            }
        }

        // Phase B — a bright core pulse and three expanding shockwave layers.
        if (age >= 13 && age <= 42) {
            if (age == 13) {
                float shakeIntensity = scene.profile == 2 ? 1.25F : scene.profile == 1 ? 0.9F : 0.6F;
                int shakeDuration = scene.profile == 2 ? 28 : scene.profile == 1 ? 23 : 18;
                PacketDistributor.sendToPlayersNear(level, null, x, y, z, 56.0,
                        new CameraShakePayload(shakeIntensity, shakeDuration));
                emit(level, scene, ParticleTypes.FLASH, x, y + 0.55 * scale, z, 1, 0, 0, 0, 0);
                burst(level, scene, WHITE, x, y + 0.55 * scale, z,
                        70 + scene.profile * 35, 0.32 * scale, 0.28 * scale,
                        0.32 * scale, 0.065);
                burst(level, scene, ParticleTypes.EXPLOSION_EMITTER, x, y + 0.45 * scale, z,
                        1, 0, 0, 0, 0);
            }
            double progress = (age - 13) / 29.0;
            if (age % 2 == 0) {
                double radius = (0.8 + progress * 5.2) * scale;
                double lift = y + (0.1 + progress * 0.8) * scale;
                ring(level, scene, ParticleTypes.ELECTRIC_SPARK, x, lift, z,
                        radius, detail, age * 0.025);
                ring(level, scene, CYAN, x, lift + 0.12 * scale, z,
                        radius * 0.82, detail / 2, -age * 0.018);
                ring(level, scene, HOT, x, lift - 0.12 * scale, z,
                        radius * 0.62, detail / 2, age * 0.032);
            }
            if (age % 4 == 0) {
                burst(level, scene, ParticleTypes.CLOUD, x, y + 0.18 * scale, z,
                        12 + scene.profile * 8, 0.8 * scale, 0.12 * scale,
                        0.8 * scale, 0.018);
            }
        }

        // Phase C — a tall spiral column with alternating hot and cool filaments.
        if (age >= 18 && age <= 57) {
            double progress = (age - 18) / 39.0;
            double height = (0.8 + progress * 6.0) * scale;
            double radius = (0.48 + Math.sin(age * 0.16) * 0.2) * scale;
            int strands = scene.profile == 2 ? 18 : scene.profile == 1 ? 12 : 8;
            helix(level, scene, HOT, x, y + height * 0.5, z, radius,
                    height, age * 0.9, strands * 3);
            helix(level, scene, GOLD, x, y + height * 0.5, z, radius * 0.68,
                    height * 0.88, -age * 0.72, strands * 2);
            if (age % 2 == 0) {
                for (int i = 0; i < strands; i++) {
                    double angle = (Math.PI * 2.0 * i / strands) + age * 0.09;
                    double px = x + Math.cos(angle) * radius;
                    double pz = z + Math.sin(angle) * radius;
                    double py = y + (0.25 + ((age + i * 3) % 18) / 18.0 * height);
                    burst(level, scene, ParticleTypes.FLAME, px, py, pz,
                            1 + scene.profile, 0.06 * scale, 0.13 * scale,
                            0.06 * scale, 0.012);
                    if (i % 2 == 0) {
                        burst(level, scene, ParticleTypes.LARGE_SMOKE, px, py + 0.35 * scale, pz,
                                1 + scene.profile, 0.08 * scale, 0.18 * scale,
                                0.08 * scale, 0.008);
                    }
                }
            }
        }

        // Phase D — a broad crown, layered cloud caps and a slow fade-out.
        if (age >= 43 && age < DURATION) {
            double progress = (age - 43) / 29.0;
            double fade = (DURATION - age) / 29.0;
            double crownY = y + (5.0 + progress * 2.0) * scale;
            double crownRadius = (1.0 + progress * 2.2) * scale;
            if (age % 2 == 0) {
                ring(level, scene, HOT, x, crownY, z, crownRadius, detail, age * 0.02);
                ring(level, scene, GOLD, x, crownY + 0.2 * scale, z,
                        crownRadius * 0.72, detail / 2, -age * 0.03);
                burst(level, scene, ParticleTypes.CLOUD, x, crownY, z,
                        18 + scene.profile * 12, 0.8 * scale * fade,
                        0.28 * scale, 0.8 * scale * fade, 0.014);
                burst(level, scene, ParticleTypes.LARGE_SMOKE, x, crownY + 0.45 * scale, z,
                        12 + scene.profile * 8, 0.65 * scale * fade,
                        0.38 * scale, 0.65 * scale * fade, 0.009);
                burst(level, scene, ParticleTypes.WHITE_ASH, x, crownY + 0.25 * scale, z,
                        8 + scene.profile * 5, 0.9 * scale * fade,
                        0.22 * scale, 0.9 * scale * fade, 0.006);
            }
            if (age % 3 == 0) {
                sphere(level, scene, WHITE, x, crownY, z,
                        Math.max(0.2, crownRadius * 0.35), Math.max(12, detail / 4));
            }
        }
    }

    private static void ring(ServerLevel level, Scene scene, ParticleOptions particle,
                             double x, double y, double z, double radius,
                             int points, double rotation) {
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0 * i / points) + rotation;
            emit(level, scene, particle,
                    x + Math.cos(angle) * radius, y,
                    z + Math.sin(angle) * radius,
                    1, 0.008, 0.012, 0.008, 0.006);
        }
    }

    private static void helix(ServerLevel level, Scene scene, ParticleOptions particle,
                              double x, double centerY, double z, double radius,
                              double height, double rotation, int points) {
        for (int i = 0; i < points; i++) {
            double progress = i / (double) points;
            double angle = progress * Math.PI * 6.0 + rotation;
            double localRadius = radius * (0.78 + 0.22 * Math.sin(progress * Math.PI));
            emit(level, scene, particle,
                    x + Math.cos(angle) * localRadius,
                    centerY - height * 0.5 + progress * height,
                    z + Math.sin(angle) * localRadius,
                    1, 0.012, 0.018, 0.012, 0.004);
        }
    }

    private static void sphere(ServerLevel level, Scene scene, ParticleOptions particle,
                               double x, double y, double z, double radius, int points) {
        int verticalSteps = Math.max(4, points / 8);
        int aroundSteps = Math.max(8, points);
        for (int v = 0; v <= verticalSteps; v++) {
            double phi = Math.PI * v / verticalSteps;
            double ringRadius = Math.sin(phi) * radius;
            double py = y + Math.cos(phi) * radius;
            for (int h = 0; h < aroundSteps; h++) {
                double theta = Math.PI * 2.0 * h / aroundSteps;
                emit(level, scene, particle,
                        x + Math.cos(theta) * ringRadius, py,
                        z + Math.sin(theta) * ringRadius,
                        1, 0.006, 0.006, 0.006, 0.003);
            }
        }
    }

    private static void burst(ServerLevel level, Scene scene, ParticleOptions particle,
                              double x, double y, double z, int count,
                              double spreadX, double spreadY, double spreadZ, double speed) {
        emit(level, scene, particle, x, y, z, count,
                spreadX, spreadY, spreadZ, speed);
    }

    private static void emit(ServerLevel level, Scene scene, ParticleOptions particle,
                              double x, double y, double z, int count,
                              double spreadX, double spreadY, double spreadZ, double speed) {
        if (scene.remainingParticlePackets <= 0) {
            return;
        }
        scene.remainingParticlePackets--;
        level.sendParticles(particle, x, y, z, count,
                spreadX, spreadY, spreadZ, speed);
    }

    private static final class Scene {
        private final ResourceKey<Level> dimension;
        private final BlockPos origin;
        private final int profile;
        private int age;
        private int remainingParticlePackets;

        private Scene(ResourceKey<Level> dimension, BlockPos origin, int profile) {
            this.dimension = dimension;
            this.origin = origin;
            this.profile = profile;
        }
    }
}
