package dev.beyondlimits.structure;

import net.minecraft.world.level.block.Block;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable component requirements for a machine structure.
 *
 * The map-based constructor and requiredComponents accessor are retained for
 * source compatibility. New machine layouts should use placement-aware
 * factories to prevent components from satisfying requirements in the wrong
 * part of the structure.
 */
public final class StructureRequirements {
    private static final StructureRequirements NONE = new StructureRequirements(Map.of());

    private final Map<Block, StructureComponentRule> rules;

    /**
     * Backwards-compatible constructor: components may occupy any position.
     */
    public StructureRequirements(Map<Block, Integer> requiredComponents) {
        Objects.requireNonNull(requiredComponents, "requiredComponents");
        Map<Block, StructureComponentRule> copy = new LinkedHashMap<>();
        for (Map.Entry<Block, Integer> entry : requiredComponents.entrySet()) {
            Block block = Objects.requireNonNull(entry.getKey(), "required component block");
            Integer count = Objects.requireNonNull(entry.getValue(), "required component count");
            copy.put(block, new StructureComponentRule(
                    block, count, StructureComponentRule.Placement.ANY
            ));
        }
        this.rules = Map.copyOf(copy);
    }

    private StructureRequirements(StructureComponentRule... componentRules) {
        Map<Block, StructureComponentRule> copy = new LinkedHashMap<>();
        for (StructureComponentRule rule : componentRules) {
            Objects.requireNonNull(rule, "component rule");
            if (copy.putIfAbsent(rule.block(), rule) != null) {
                throw new IllegalArgumentException("Only one rule per component block is allowed");
            }
        }
        this.rules = Map.copyOf(copy);
    }

    public static StructureRequirements none() {
        return NONE;
    }

    public static StructureRequirements of(Block block, int minimumCount) {
        return requiring(block, minimumCount, StructureComponentRule.Placement.ANY);
    }

    public static StructureRequirements inCasing(Block block, int minimumCount) {
        return requiring(block, minimumCount, StructureComponentRule.Placement.CASING);
    }

    public static StructureRequirements inInterior(Block block, int minimumCount) {
        return requiring(block, minimumCount, StructureComponentRule.Placement.INTERIOR);
    }

    public static StructureRequirements requiring(
            Block block, int minimumCount, StructureComponentRule.Placement placement
    ) {
        return new StructureRequirements(new StructureComponentRule(block, minimumCount, placement));
    }

    /** Creates a combined layout from several independently placed components. */
    public static StructureRequirements ofRules(StructureComponentRule... componentRules) {
        Objects.requireNonNull(componentRules, "componentRules");
        return componentRules.length == 0 ? NONE : new StructureRequirements(componentRules.clone());
    }

    public Map<Block, Integer> requiredComponents() {
        Map<Block, Integer> counts = new LinkedHashMap<>();
        rules.forEach((block, rule) -> counts.put(block, rule.minimumCount()));
        return Map.copyOf(counts);
    }

    public Map<Block, StructureComponentRule> rules() {
        return rules;
    }

    public boolean isSatisfiedBy(Map<Block, Integer> foundComponents) {
        for (StructureComponentRule rule : rules.values()) {
            if (foundComponents.getOrDefault(rule.block(), 0) < rule.minimumCount()) {
                return false;
            }
        }
        return true;
    }
}
