package dev.beyondlimits.vfx.client;

import dev.beyondlimits.BeyondLimits;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/** Owns the separate UV + vertex tint + Sampler0 material shader. */
@EventBusSubscriber(
        modid = BeyondLimits.MOD_ID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class VfxTexturedShaderRegistry {
    private static volatile ShaderInstance softMaskShader;

    private VfxTexturedShaderRegistry() {}

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        ResourceLocation shaderId = ResourceLocation.fromNamespaceAndPath(
                BeyondLimits.MOD_ID, "core/vfx_soft_mask"
        );
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            shaderId,
                            DefaultVertexFormat.POSITION_TEX_COLOR
                    ),
                    shader -> softMaskShader = shader
            );
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Failed to load Beyond Limits textured VFX shader: " + shaderId,
                    exception
            );
        }
    }

    /** Null during startup/reload means the caller must use the legacy fallback. */
    public static ShaderInstance softMaskShader() {
        return softMaskShader;
    }
}
