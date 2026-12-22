package dev.beyondlimits.vfx.config;

/** Client-side visual density presets; these never affect gameplay. */
public enum VfxQuality {
    LOW(0.45F, 0.50F, 0.65F, 1),
    MEDIUM(0.72F, 0.75F, 0.85F, 3),
    HIGH(1.00F, 1.00F, 1.00F, 5),
    ULTRA(1.35F, 1.35F, 1.15F, 7);

    private final float particleDensity;
    private final float visualRadius;
    private final float glowIntensity;
    private final int maxConcurrentLayers;

    VfxQuality(float particleDensity, float visualRadius,
               float glowIntensity, int maxConcurrentLayers) {
        this.particleDensity = particleDensity;
        this.visualRadius = visualRadius;
        this.glowIntensity = glowIntensity;
        this.maxConcurrentLayers = maxConcurrentLayers;
    }

    public float particleDensity() { return particleDensity; }
    public float visualRadius() { return visualRadius; }
    public float glowIntensity() { return glowIntensity; }
    public int maxConcurrentLayers() { return maxConcurrentLayers; }

    public static VfxQuality fromIndex(int index) {
        VfxQuality[] values = values();
        return values[Math.max(0, Math.min(values.length - 1, index))];
    }
}
