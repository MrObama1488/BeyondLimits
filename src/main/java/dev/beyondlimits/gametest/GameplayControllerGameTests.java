package dev.beyondlimits.gametest;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.block.entity.EffectConsoleBlockEntity;
import dev.beyondlimits.machine.MachineState;
import dev.beyondlimits.machine.MachineEnergyConfig;
import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.structure.GeometryProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.Map;
import java.util.UUID;

/**
 * Runtime regression coverage for the server-owned machine controller.
 * These tests exercise the common Block Entity contract on a real GameTest server.
 */
@GameTestHolder(BeyondLimits.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GameplayControllerGameTests {
    private GameplayControllerGameTests() {
    }

    @GameTest(template = "empty", templateNamespace = BeyondLimits.MOD_ID)
    public static void controllerStartsWithSafeDefaults(GameTestHelper helper) {
        EffectConsoleBlockEntity controller = placeController(helper);
        helper.assertTrue(controller.getMachineId() != null, "Controller must have a persistent identity");
        helper.assertValueEqual(controller.getMachineState(), MachineState.IDLE,
                "New controller must start idle");
        helper.assertValueEqual(controller.getEnergyCapacity(), 100_000,
                "Default capacity must be bounded and deterministic");
        helper.assertValueEqual(controller.getStoredEnergy(), 0,
                "New controller must not invent stored energy");
        helper.assertTrue(!controller.isStructureValidated(),
                "A new controller must not claim an unvalidated structure");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = BeyondLimits.MOD_ID)
    public static void validatedStructureBindingSurvivesNbtRoundTrip(GameTestHelper helper) {
        EffectConsoleBlockEntity controller = placeController(helper);
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos max = helper.absolutePos(new BlockPos(3, 3, 3));
        Map<String, Integer> components = Map.of("beyondlimits:effect_console", 1);

        helper.assertTrue(controller.bindValidatedStructure(
                level, min, max, GeometryProfile.RAISED_FLOOR_CUBOID, components
        ), "A controller inside valid bounded structure coordinates must bind");

        CompoundTag saved = controller.saveWithFullMetadata(level.registryAccess());
        EffectConsoleBlockEntity restored = new EffectConsoleBlockEntity(
                controller.getBlockPos(), controller.getBlockState()
        );
        restored.loadWithComponents(saved, level.registryAccess());

        helper.assertValueEqual(restored.getMachineId(), controller.getMachineId(),
                "Machine identity must survive NBT save/load");
        helper.assertTrue(restored.isStructureValidated(),
                "Validated structure flag must survive NBT save/load");
        helper.assertValueEqual(restored.getStructureMinPos(), min,
                "Structure minimum must survive NBT save/load");
        helper.assertValueEqual(restored.getStructureMaxPos(), max,
                "Structure maximum must survive NBT save/load");
        helper.assertValueEqual(restored.getStructureProfile(), GeometryProfile.RAISED_FLOOR_CUBOID,
                "Geometry profile must survive NBT save/load");
        helper.assertValueEqual(restored.getInstalledComponents().get("beyondlimits:effect_console"), 1,
                "Installed component counts must survive NBT save/load");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = BeyondLimits.MOD_ID)
    public static void invalidBindingDoesNotOverwriteExistingStructure(GameTestHelper helper) {
        EffectConsoleBlockEntity controller = placeController(helper);
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos max = helper.absolutePos(new BlockPos(3, 3, 3));

        helper.assertTrue(controller.bindValidatedStructure(
                level, min, max, GeometryProfile.RAISED_FLOOR_CUBOID,
                Map.of("beyondlimits:effect_console", 1)
        ), "Initial valid structure binding must succeed");

        BlockPos invalidMin = helper.absolutePos(new BlockPos(4, 1, 1));
        BlockPos invalidMax = helper.absolutePos(new BlockPos(6, 3, 3));
        helper.assertTrue(!controller.bindValidatedStructure(
                level, invalidMin, invalidMax, GeometryProfile.HOLLOW_CUBOID,
                Map.of("beyondlimits:effect_console", 1)
        ), "A structure that does not contain its controller must be rejected");
        helper.assertValueEqual(controller.getStructureMinPos(), min,
                "Rejected binding must leave the previous structure intact");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = BeyondLimits.MOD_ID)
    public static void unsupportedFutureSchemaFallsBackSafely(GameTestHelper helper) {
        EffectConsoleBlockEntity controller = placeController(helper);
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos max = helper.absolutePos(new BlockPos(3, 3, 3));
        helper.assertTrue(controller.bindValidatedStructure(
                level, min, max, GeometryProfile.RAISED_FLOOR_CUBOID,
                Map.of("beyondlimits:effect_console", 1)
        ), "Initial structure binding must succeed");

        CompoundTag futureTag = controller.saveWithFullMetadata(level.registryAccess());
        futureTag.putInt("DataVersion", 999);
        futureTag.putInt("StoredEnergy", Integer.MAX_VALUE);

        EffectConsoleBlockEntity restored = new EffectConsoleBlockEntity(
                controller.getBlockPos(), controller.getBlockState()
        );
        restored.loadWithComponents(futureTag, level.registryAccess());

        helper.assertValueEqual(restored.getMachineState(), MachineState.IDLE,
                "Unknown future schema must not be interpreted as a known state");
        helper.assertValueEqual(restored.getStoredEnergy(), 0,
                "Unknown future schema must not import untrusted energy values");
        helper.assertValueEqual(restored.getEnergyCapacity(), 100_000,
                "Unknown future schema must use safe capacity defaults");
        helper.assertTrue(!restored.isStructureValidated(),
                "Unknown future schema must not retain an unverified structure binding");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = BeyondLimits.MOD_ID)
    public static void eventHistoryRemainsBounded(GameTestHelper helper) {
        EffectConsoleBlockEntity controller = placeController(helper);
        for (int i = 0; i < 10; i++) {
            controller.recordEvent("machine.event." + i);
        }

        helper.assertValueEqual(controller.getRecentEvents().size(), 8,
                "Controller event history must retain at most eight entries");
        helper.assertValueEqual(controller.getRecentEvents().get(0), "machine.event.2",
                "Oldest events must be evicted first");
        controller.recordEvent("x".repeat(256));
        helper.assertValueEqual(controller.getRecentEvents().get(7).length(), 128,
                "Event diagnostic strings must be length-bounded");
        helper.succeed();
    }


    @GameTest(template = "empty", templateNamespace = BeyondLimits.MOD_ID)
    public static void controllerEnergyIsBoundedServerSide(GameTestHelper helper) {
        EffectConsoleBlockEntity controller = placeController(helper);
        int perTick = MachineEnergyConfig.CONSOLE_MAX_RECEIVE_PER_TICK;
        helper.assertValueEqual(controller.receiveMachineEnergy(perTick * 10, true), perTick,
                "Energy simulation must respect the receive limit");
        helper.assertValueEqual(controller.getStoredEnergy(), 0,
                "Simulated energy receipt must not mutate storage");
        helper.assertValueEqual(controller.receiveMachineEnergy(perTick * 10, false), perTick,
                "Committed energy receipt must respect the receive limit");
        helper.assertValueEqual(controller.getStoredEnergy(), perTick,
                "Committed energy receipt must update storage");
        helper.assertValueEqual(controller.receiveMachineEnergy(perTick, false), 0,
                "The controller must not exceed its receive budget in one server tick");
        helper.assertTrue(!controller.canExtractMachineEnergy(),
                "The Effect Console must remain an input-only network node");

        helper.runAfterDelay(1, () -> {
            controller.receiveMachineEnergy(perTick, false);
            helper.runAfterDelay(1, () -> {
                controller.receiveMachineEnergy(perTick, false);
                helper.assertValueEqual(controller.getStoredEnergy(), perTick * 3,
                        "Receive budget must reset on each new server tick");
                helper.assertTrue(controller.consumeMachineEnergy(5_000),
                        "Operation consumption must not be restricted by network extraction throughput");
                helper.assertValueEqual(controller.getStoredEnergy(), 1_000,
                        "Atomic operation consumption must subtract the full requested cost");
                helper.assertTrue(!controller.consumeMachineEnergy(2_000),
                        "Unaffordable energy consumption must fail without draining storage");
                helper.assertValueEqual(controller.getStoredEnergy(), 1_000,
                        "A failed operation cost must leave storage unchanged");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = BeyondLimits.MOD_ID)
    public static void controllerAutomaticallyTracksChargingAndReadyState(GameTestHelper helper) {
        EffectConsoleBlockEntity controller = placeController(helper);
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos max = helper.absolutePos(new BlockPos(3, 3, 3));
        helper.assertTrue(controller.bindValidatedStructure(
                level, min, max, GeometryProfile.RAISED_FLOOR_CUBOID,
                Map.of("beyondlimits:effect_console", 1)
        ), "A valid structure must be required before charging can progress");

        controller.getEnergyBuffer().loadStored(10_000);
        helper.runAfterDelay(1, () -> {
            helper.assertValueEqual(controller.getMachineState(), MachineState.CHARGING,
                    "A validated controller with partial energy must enter CHARGING");
            helper.assertValueEqual(controller.getChargeProgress(), 12,
                    "Charge progress must be derived from the configured ready threshold");
            controller.getEnergyBuffer().loadStored(MachineEnergyConfig.CONSOLE_READY_THRESHOLD);
            helper.runAfterDelay(1, () -> {
                helper.assertValueEqual(controller.getMachineState(), MachineState.READY,
                        "The controller must enter READY at its configured energy threshold");
                helper.assertValueEqual(controller.getChargeProgress(), 100,
                        "Ready state must expose complete charge progress");
                helper.succeed();
            });
        });
    }

    private static EffectConsoleBlockEntity placeController(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.getLevel().setBlock(pos, ModBlocks.EFFECT_CONSOLE.get().defaultBlockState(), 3);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(pos);
        if (!(blockEntity instanceof EffectConsoleBlockEntity controller)) {
            throw new IllegalStateException("Effect Console did not create its controller Block Entity");
        }
        return controller;
    }
}
