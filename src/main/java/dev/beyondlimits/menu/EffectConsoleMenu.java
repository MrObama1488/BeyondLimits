package dev.beyondlimits.menu;

import dev.beyondlimits.block.EffectConsoleBlock;
import dev.beyondlimits.client.VisualEffectShowcase;
import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class EffectConsoleMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerData data;

    public EffectConsoleMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        super(ModMenus.EFFECT_CONSOLE.get(), containerId);
        this.blockPos = blockPos;
        this.data = new SimpleContainerData(1);
        if (inventory.player.level().getBlockState(blockPos).hasProperty(EffectConsoleBlock.PROFILE)) {
            this.data.set(0, inventory.player.level().getBlockState(blockPos).getValue(EffectConsoleBlock.PROFILE));
        } else {
            this.data.set(0, 1);
        }
        addDataSlots(data);
    }

    public int getProfile() {
        return data.get(0);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId < 0 || buttonId > 3 || !stillValid(player)) return false;
        if (player.level().isClientSide) return true;
        var state = player.level().getBlockState(blockPos);
        if (!state.is(ModBlocks.EFFECT_CONSOLE.get())) return false;

        if (buttonId == 3) {
            if (player.level() instanceof ServerLevel serverLevel) {
                VisualEffectShowcase.play(serverLevel, blockPos, getProfile());
                player.displayClientMessage(Component.translatable("message.beyondlimits.preview_started"), true);
            }
            return true;
        }

        if (!state.hasProperty(EffectConsoleBlock.PROFILE)) return false;
        player.level().setBlock(blockPos, state.setValue(EffectConsoleBlock.PROFILE, buttonId), 3);
        data.set(0, buttonId);
        String[] keys = {"subtle", "standard", "cinematic"};
        player.displayClientMessage(Component.translatable("message.beyondlimits.profile." + keys[buttonId]), true);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(blockPos).is(ModBlocks.EFFECT_CONSOLE.get())
                && player.position().distanceToSqr(Vec3.atCenterOf(blockPos)) <= 64.0;
    }
}
