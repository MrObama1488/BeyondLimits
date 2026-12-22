package dev.beyondlimits.vfx.client;

import dev.beyondlimits.BeyondLimits;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.vertex.DefaultVertexFormat;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/**
 * Owns reload-safe registration of the first custom VFX shader.
 *
 * The shader is deliberately registered separately from the particle renderer:
 * later GPU geometry passes can consume it without coupling shader lifecycle to scenes.
 */
@EventBusSubscriber(
        modid = BeyondLimits.MOD_ID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class VfxShaderRegistry {
    private static volatile ShaderInstance glowShader;

    private VfxShaderRegistry() {
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        ResourceLocation shaderId = ResourceLocation.fromNamespaceAndPath(
                BeyondLimits.MOD_ID, "core/vfx_glow"
        );
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            shaderId,
                            DefaultVertexFormat.POSITION_COLOR
                    ),
                    shader -> glowShader = shader
            );
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Failed to load Beyond Limits VFX glow shader: " + shaderId,
                    exception
            );
        }
    }

    /**
     * Returns the currently loaded instance, or null until resource loading completes.
     * Callers must tolerate null during startup and resource reload.
     */
    public static ShaderInstance glowShader() {
        return glowShader;
    }
}
