package dev.beyondlimits.client;

import dev.beyondlimits.machine.MachineState;
import dev.beyondlimits.menu.EffectConsoleMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class EffectConsoleScreen extends AbstractContainerScreen<EffectConsoleMenu> {
    private static final String[] PROFILE_KEYS = {"subtle", "standard", "cinematic"};

    public EffectConsoleScreen(EffectConsoleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 276;
        imageHeight = 246;
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < PROFILE_KEYS.length; i++) {
            final int profile = i;
            Component label = Component.translatable("menu.beyondlimits.effect_console." + PROFILE_KEYS[i]);
            addRenderableWidget(Button.builder(label, button ->
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, profile))
                    .bounds(leftPos + 18 + i * 80, topPos + 101, 72, 20)
                    .build());
        }
        addRenderableWidget(Button.builder(
                        Component.translatable("menu.beyondlimits.effect_console.preview"),
                        button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 3))
                .bounds(leftPos + 24, topPos + 132, 228, 24)
                .build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF20A111A);
        graphics.fill(leftPos + 5, topPos + 5, leftPos + imageWidth - 5, topPos + 36, 0xFF243746);
        graphics.fill(leftPos + 12, topPos + 43, leftPos + imageWidth - 12, topPos + 94, 0xFF182630);
        graphics.fill(leftPos + 18, topPos + 84, leftPos + imageWidth - 18, topPos + 88, 0xFF344A57);
        if (menu.hasController()) {
            int capacity = Math.max(0, menu.getEnergyCapacity());
            int stored = Math.max(0, menu.getStoredEnergy());
            int barWidth = capacity == 0 ? 0 : (int) ((long) Math.min(stored, capacity) * 240L / capacity);
            if (barWidth > 0) graphics.fill(leftPos + 18, topPos + 84, leftPos + 18 + barWidth, topPos + 88, 0xFF39C6B0);
        }
        graphics.fill(leftPos + 12, topPos + 161, leftPos + imageWidth - 12, topPos + 225, 0xFF182630);
        graphics.fill(leftPos + 12, topPos + 232, leftPos + imageWidth - 12, topPos + 233, 0xFF405766);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 14, 13, 0xFFFFFFFF, false);
        graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.description"), 14, 43, 0xFFB7C8D2, false);
        if (menu.hasController()) {
            MachineState state = menu.getMachineState();
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.machine_state",
                    Component.translatable("menu.beyondlimits.machine_state." + state.name().toLowerCase())), 14, 58, 0xFFE7F0F5, false);
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.energy",
                    menu.getStoredEnergy(), menu.getEnergyCapacity()), 14, 72, 0xFF83D6D0, false);
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.progress",
                    menu.getChargeProgress(), menu.getOperationProgress()), 14, 90, 0xFF9FB5C3, false);
        } else {
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.controller_missing"), 14, 62, 0xFFFFB27D, false);
        }
        if (menu.hasSavedScan()) {
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.saved_scan"), 14, 168, 0xFF83D6B0, false);
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.dimensions",
                    menu.getScanWidth(), menu.getScanHeight(), menu.getScanDepth()), 14, 182, 0xFFE7F0F5, false);
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.volume",
                    menu.getScanInterior(), menu.getScanShell()), 14, 196, 0xFFB7C8D2, false);
        } else {
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.no_scan"), 14, 182, 0xFF9FB5C3, false);
        }
        Component selected = Component.translatable("menu.beyondlimits.effect_console.selected",
                Component.translatable("menu.beyondlimits.effect_console." + PROFILE_KEYS[menu.getProfile()]));
        graphics.drawString(font, selected, 14, 218, 0xFFE7F0F5, false);
    }
}
