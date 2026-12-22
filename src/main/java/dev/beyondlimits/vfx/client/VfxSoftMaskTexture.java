package dev.beyondlimits.vfx.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Creates a small deterministic radial RGBA mask without external asset tooling. */
public final class VfxSoftMaskTexture {
    public static final ResourceLocation TEXTURE_ID = ResourceLocation.fromNamespaceAndPath(
            "beyondlimits", "dynamic/vfx_soft_mask"
    );
    private static final int SIZE = 64;
    private static boolean registered;

    private VfxSoftMaskTexture() {}

    public static void ensureRegistered() {
        if (registered) return;
        if (!RenderSystem.isOnRenderThread()) {
            throw new IllegalStateException("VFX soft-mask texture must be created on the render thread");
        }

        NativeImage image = new NativeImage(NativeImage.Format.RGBA, SIZE, SIZE, false);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double dx = ((x + 0.5D) / SIZE) * 2.0D - 1.0D;
                double dy = ((y + 0.5D) / SIZE) * 2.0D - 1.0D;
                double radius = Math.sqrt(dx * dx + dy * dy);
                double t = clamp((1.0D - radius) / 0.72D);
                double alpha = t * t * (3.0D - 2.0D * t);
                int a = (int) Math.round(alpha * 255.0D);
                image.setPixelRGBA(x, y, NativeImage.pack(255, 255, 255, a));
            }
        }

        Minecraft.getInstance().getTextureManager().register(
                TEXTURE_ID, new DynamicTexture(image)
        );
        registered = true;
    }

    private static double clamp(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }
}
