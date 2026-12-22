package dev.beyondlimits.gametest;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.structure.GeometryProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Executable regression tests for the pure geometry rules used by the Surveyor
 * and Gameplay structure validator.
 *
 * These tests intentionally avoid renderer and client classes: the GameTest
 * server validates the common gameplay contract in a real Minecraft runtime.
 */
@GameTestHolder(BeyondLimits.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GameplayGeometryGameTests {
    private GameplayGeometryGameTests() {
    }

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void hollowCuboidRequiresOnlyItsBoundary(GameTestHelper helper) {
        GeometryProfile profile = GeometryProfile.HOLLOW_CUBOID;

        helper.assertTrue(profile.requiresCasing(true),
                "HOLLOW_CUBOID must require casing on the outer boundary");
        helper.assertTrue(!profile.requiresCasing(false),
                "HOLLOW_CUBOID must leave its interior empty");
        helper.assertValueEqual(profile.interiorVolume(5, 5, 5), 27,
                "HOLLOW_CUBOID interior volume");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void solidCuboidRequiresEveryPosition(GameTestHelper helper) {
        GeometryProfile profile = GeometryProfile.SOLID_CUBOID;

        helper.assertTrue(profile.requiresCasing(true),
                "SOLID_CUBOID must require casing on the boundary");
        helper.assertTrue(profile.requiresCasing(false),
                "SOLID_CUBOID must also require casing in the interior");
        helper.assertValueEqual(profile.interiorVolume(5, 5, 5), 0,
                "SOLID_CUBOID interior volume");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void raisedFloorCuboidRequiresItsInternalFloor(GameTestHelper helper) {
        GeometryProfile profile = GeometryProfile.RAISED_FLOOR_CUBOID;

        helper.assertTrue(profile.requiresCasing(false, 2, 1, 2, 5, 5, 5),
                "RAISED_FLOOR_CUBOID must require casing on the raised inner floor");
        helper.assertTrue(!profile.requiresCasing(false, 2, 2, 2, 5, 5, 5),
                "RAISED_FLOOR_CUBOID must leave the chamber above the floor empty");
        helper.assertTrue(!profile.requiresCasing(false, 0, 1, 2, 5, 5, 5),
                "The raised floor must not extend into the outer boundary");
        helper.assertValueEqual(profile.interiorVolume(5, 5, 5), 18,
                "RAISED_FLOOR_CUBOID remaining interior volume");
        helper.succeed();
    }
}
