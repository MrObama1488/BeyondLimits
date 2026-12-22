package dev.beyondlimits.structure;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable component requirements for a machine structure.
 *
 * The map-based constructor and requiredComponents accessor are retained for
 * source compatibility. New machine layouts should use placement-aware rules
 * with minimum and maximum counts.
 */
public final class StructureRequirements {
    private static final StructureRequirements NONE = new StructureRequirements(Map.of());

    private final Map<Block, StructureComponentRule> rules;

    /** Backwards-compatible constructor: components may occupy any position with no maximum. */
    public StructureRequirements(Map<Block, Integer> requiredComponents) {
        Objects.requireNonNull(requiredComponents, "requiredComponents");
        Map<Block, StructureComponentRule> copy = new LinkedHashMap<>();
        for (Map.Entry<Block, Integer> entry : requiredComponents.entrySet()) {
            Block block = Objects.requireNonNull(entry.getKey(), "required component block");
            Integer count = Objects.requireNonNull(entry.getValue(), "required component count");
            copy.put(block, new StructureComponentRule(
                    block, count, Integer.MAX_VALUE, StructureComponentRule.Placement.ANY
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
        return requiring(block, minimumCount, Integer.MAX_VALUE, StructureComponentRule.Placement.ANY);
    }

    public static StructureRequirements inCasing(Block block, int minimumCount) {
        return requiring(block, minimumCount, Integer.MAX_VALUE, StructureComponentRule.Placement.CASING);
    }

    public static StructureRequirements inInterior(Block block, int minimumCount) {
        return requiring(block, minimumCount, Integer.MAX_VALUE, StructureComponentRule.Placement.INTERIOR);
    }

    public static StructureRequirements exact(
            Block block, int count, StructureComponentRule.Placement placement
    ) {
        return requiring(block, count, count, placement);
    }

    public static StructureRequirements requiring(
            Block block,
            int minimumCount,
            int maximumCount,
            StructureComponentRule.Placement placement
    ) {
        return new StructureRequirements(
                new StructureComponentRule(block, minimumCount, maximumCount, placement)
        );
    }

    public static StructureRequirements requiring(
            Block block, int minimumCount, StructureComponentRule.Placement placement
    ) {
        return requiring(block, minimumCount, Integer.MAX_VALUE, placement);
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
            if (!rule.countIsValid(foundComponents.getOrDefault(rule.block(), 0))) {
                return false;
            }
        }
        return true;
    }

    public boolean hasExceededMaximum(Map<Block, Integer> foundComponents) {
        for (StructureComponentRule rule : rules.values()) {
            if (foundComponents.getOrDefault(rule.block(), 0) > rule.maximumCount()) {
                return true;
            }
        }
        return false;
    }

    /** Stable registry-based diagnostics suitable for logs and translated UI messages. */
    public List<String> describeIssues(Map<Block, Integer> foundComponents) {
        List<String> issues = new ArrayList<>();
        for (StructureComponentRule rule : rules.values()) {
            int found = foundComponents.getOrDefault(rule.block(), 0);
            if (!rule.countIsValid(found)) {
                String blockId = BuiltInRegistries.BLOCK.getKey(rule.block()).toString();
                issues.add(blockId + "|found=" + found
                        + "|required=" + rule.minimumCount() + ".." + rule.maximumCount());
            }
        }
        return List.copyOf(issues);
    }

    public Map<String, Integer> componentCountsById(Map<Block, Integer> foundComponents) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        foundComponents.forEach((block, count) ->
                counts.put(BuiltInRegistries.BLOCK.getKey(block).toString(), count));
        return Map.copyOf(counts);
    }
}
