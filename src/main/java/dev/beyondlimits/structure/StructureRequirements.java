package dev.beyondlimits.structure;

import net.minecraft.world.level.block.Block;

import java.util.Map;
import java.util.Objects;

/**
 * Immutable minimum-count requirements for machine-specific structure parts.
 *
 * A required component replaces a casing/air position during validation, so
 * components can be placed in either the shell or the interior. This class
 * intentionally contains no machine-specific registry references.
 */
public record StructureRequirements(Map<Block, Integer> requiredComponents) {
    private static final StructureRequirements NONE = new StructureRequirements(Map.of());

    public StructureRequirements {
        Objects.requireNonNull(requiredComponents, "requiredComponents");
        requiredComponents = Map.copyOf(requiredComponents);
        for (Map.Entry<Block, Integer> entry : requiredComponents.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "required component block");
            if (entry.getValue() == null || entry.getValue() < 1) {
                throw new IllegalArgumentException("Required component counts must be positive");
            }
        }
    }

    public static StructureRequirements none() {
        return NONE;
    }

    public static StructureRequirements of(Block block, int minimumCount) {
        Objects.requireNonNull(block, "block");
        if (minimumCount < 1) {
            throw new IllegalArgumentException("minimumCount must be positive");
        }
        return new StructureRequirements(Map.of(block, minimumCount));
    }

    public boolean isSatisfiedBy(Map<Block, Integer> foundComponents) {
        for (Map.Entry<Block, Integer> requirement : requiredComponents.entrySet()) {
            if (foundComponents.getOrDefault(requirement.getKey(), 0) < requirement.getValue()) {
                return false;
            }
        }
        return true;
    }
}
