package dev.beyondlimits.menu;

import dev.beyondlimits.block.EffectConsoleBlock;
import dev.beyondlimits.block.entity.EffectConsoleBlockEntity;
import dev.beyondlimits.machine.MachineState;
import dev.beyondlimits.gameplay.VfxGameplayTrigger;
import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.registry.ModMenus;
import dev.beyondlimits.structure.SavedStructureData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class EffectConsoleMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final Level level;
    private final ContainerData data;

    public EffectConsoleMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        super(ModMenus.EFFECT_CONSOLE.get(), containerId);
        this.blockPos = blockPos.immutable();
        this.level = inventory.player.level();
        this.data = new SimpleContainerData(17);

        // Menu construction must not trigger a chunk load just to initialize its display data.
        if (inventory.player.level().hasChunkAt(this.blockPos)) {
            var state = inventory.player.level().getBlockState(this.blockPos);
            if (state.hasProperty(EffectConsoleBlock.PROFILE)) {
                this.data.set(0, state.getValue(EffectConsoleBlock.PROFILE));
            } else {
                this.data.set(0, 1);
            }

            if (inventory.player.level() instanceof ServerLevel serverLevel) {
                String dimension = serverLevel.dimension().location().toString();
                SavedStructureData.LastScan scan =
                        SavedStructureData.get(serverLevel).getScanContaining(dimension, this.blockPos);
                if (scan != null) {
                    data.set(1, 1);
                    data.set(2, scan.width());
                    data.set(3, scan.height());
                    data.set(4, scan.depth());
                    data.set(5, scan.interiorVolume());
                    data.set(6, scan.shellBlocks());
                }
            }
        } else {
            // Safe defaults; stillValid() will reject interaction until the chunk is loaded.
            this.data.set(0, 1);
        }
        syncControllerSnapshot();
        addDataSlots(data);
    }

    private void syncControllerSnapshot() {
        if (!level.hasChunkAt(blockPos)) {
            return;
        }
        if (level.getBlockEntity(blockPos) instanceof EffectConsoleBlockEntity controller) {
            data.set(7, 1);
            data.set(8, controller.getMachineState().ordinal());
            writeSplitInt(data, 9, controller.getStoredEnergy());
            writeSplitInt(data, 11, controller.getEnergyCapacity());
            writeSplitInt(data, 13, controller.getChargeProgress());
            writeSplitInt(data, 15, controller.getOperationProgress());
        } else {
            for (int i = 7; i < 17; i++) {
                data.set(i, 0);
            }
        }
    }

    @Override
    public void broadcastChanges() {
        if (!level.isClientSide) {
            syncControllerSnapshot();
        }
        super.broadcastChanges();
    }

    public int getProfile() { return data.get(0); }
    public boolean hasSavedScan() { return data.get(1) != 0; }
    public int getScanWidth() { return data.get(2); }
    public int getScanHeight() { return data.get(3); }
    public int getScanDepth() { return data.get(4); }
    public int getScanInterior() { return data.get(5); }
    public int getScanShell() { return data.get(6); }
    public boolean hasController() { return data.get(7) != 0; }
    public MachineState getMachineState() { return MachineState.fromId(data.get(8)); }
    public int getStoredEnergy() { return readSplitInt(data, 9); }
    public int getEnergyCapacity() { return readSplitInt(data, 11); }
    public int getChargeProgress() { return readSplitInt(data, 13); }
    public int getOperationProgress() { return readSplitInt(data, 15); }

    private static void writeSplitInt(ContainerData data, int index, int value) {
        data.set(index, value & 0xFFFF);
        data.set(index + 1, (value >>> 16) & 0xFFFF);
    }

    private static int readSplitInt(ContainerData data, int index) {
        return (data.get(index) & 0xFFFF) | ((data.get(index + 1) & 0xFFFF) << 16);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId < 0 || buttonId > 3 || !stillValid(player)) return false;
        if (player.level().isClientSide) return true;
        var state = player.level().getBlockState(blockPos);
        if (!state.is(ModBlocks.EFFECT_CONSOLE.get())) return false;

        if (!state.hasProperty(EffectConsoleBlock.PROFILE)) return false;
        int authoritativeProfile = state.getValue(EffectConsoleBlock.PROFILE);
        data.set(0, authoritativeProfile);

        if (buttonId == 3) {
            if (!(player.level() instanceof ServerLevel serverLevel)) return false;
            VfxGameplayTrigger.StartResult result = VfxGameplayTrigger.startConsoleShowcase(
                    serverLevel, blockPos, authoritativeProfile);
            player.displayClientMessage(Component.translatable(result.translationKey()), true);
            return result.started();
        }

        player.level().setBlock(blockPos, state.setValue(EffectConsoleBlock.PROFILE, buttonId), 3);
        data.set(0, buttonId);
        String[] keys = {"subtle", "standard", "cinematic"};
        player.displayClientMessage(Component.translatable("message.beyondlimits.profile." + keys[buttonId]), true);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        return player.level().hasChunkAt(blockPos)
                && player.level().getBlockState(blockPos).is(ModBlocks.EFFECT_CONSOLE.get())
                && player.position().distanceToSqr(Vec3.atCenterOf(blockPos)) <= 64.0;
    }
}
