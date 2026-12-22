package dev.beyondlimits.vfx.core;

/** Deterministic easing functions for client-side phase animation. */
public enum VfxEasing {
    LINEAR {
        @Override public float apply(float value) { return clamp(value); }
    },
    SMOOTH_STEP {
        @Override public float apply(float value) {
            float t = clamp(value);
            return t * t * (3.0F - 2.0F * t);
        }
    },
    EASE_OUT_CUBIC {
        @Override public float apply(float value) {
            float inverse = 1.0F - clamp(value);
            return 1.0F - inverse * inverse * inverse;
        }
    };

    public abstract float apply(float value);

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
