package dev.beyondlimits.machine;

import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.structure.GeometryProfile;
import dev.beyondlimits.structure.StructureComponentRule;
import dev.beyondlimits.structure.StructureRequirements;

/**
 * Declarative recipe for a buildable machine layout.
 *
 * <p>New functional modules are added here by supplying their registered
 * block, count range and permitted placement. The validator remains generic.</p>
 */
public record MachineLayout(
        String id,
        GeometryProfile geometryProfile,
        StructureRequirements requirements
) {
    public MachineLayout {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("layout id must not be blank");
        }
        if (geometryProfile == null || requirements == null) {
            throw new NullPointerException("layout fields must not be null");
        }
    }

    /**
     * Initial compatible layout. The console is currently the only registered
     * functional module; later component blocks can be added without changing
     * the scanner contract.
     */
    public static MachineLayout standard() {
        return new MachineLayout(
                "standard",
                GeometryProfile.RAISED_FLOOR_CUBOID,
                StructureRequirements.ofRules(
                        new StructureComponentRule(
                                ModBlocks.EFFECT_CONSOLE.get(),
                                1,
                                1,
                                StructureComponentRule.Placement.INTERIOR
                        )
                )
        );
    }
}
