package dev.beyondlimits.client;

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
        imageWidth = 260;
        imageHeight = 218;
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < PROFILE_KEYS.length; i++) {
            final int profile = i;
            Component label = Component.translatable("menu.beyondlimits.effect_console." + PROFILE_KEYS[i]);
            addRenderableWidget(Button.builder(label, button ->
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, profile))
                    .bounds(leftPos + 17 + i * 75, topPos + 84, 66, 22)
                    .build());
        }
        addRenderableWidget(Button.builder(
                        Component.translatable("menu.beyondlimits.effect_console.preview"),
                        button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 3))
                .bounds(leftPos + 28, topPos + 126, 204, 28)
                .build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF20A111A);
        graphics.fill(leftPos + 5, topPos + 5, leftPos + imageWidth - 5, topPos + 37, 0xFF243746);
        graphics.fill(leftPos + 12, topPos + 48, leftPos + imageWidth - 12, topPos + 76, 0xFF182630);
        graphics.fill(leftPos + 12, topPos + 116, leftPos + imageWidth - 12, topPos + 160, 0xFF182630);
        graphics.fill(leftPos + 12, topPos + 184, leftPos + imageWidth - 12, topPos + 185, 0xFF405766);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 14, 14, 0xFFFFFFFF, false);
        graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.description"),
                14, 56, 0xFFB7C8D2, false);
        if (menu.hasSavedScan()) {
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.saved_scan"), 
                    14, 148, 0xFF83D6B0, false);
            graphics.drawString(font, Component.translatable(
                    "menu.beyondlimits.effect_console.dimensions",
                    menu.getScanWidth(), menu.getScanHeight(), menu.getScanDepth()),
                    14, 160, 0xFFE7F0F5, false);
            graphics.drawString(font, Component.translatable(
                    "menu.beyondlimits.effect_console.volume",
                    menu.getScanInterior(), menu.getScanShell()),
                    14, 172, 0xFFB7C8D2, false);
        } else {
            graphics.drawString(font, Component.translatable("menu.beyondlimits.effect_console.no_scan"),
                    14, 160, 0xFF9FB5C3, false);
        }
        Component selected = Component.translatable(
                "menu.beyondlimits.effect_console.selected",
                Component.translatable("menu.beyondlimits.effect_console." + PROFILE_KEYS[menu.getProfile()]));
        graphics.drawString(font, selected, 14, 194, 0xFFE7F0F5, false);
    }
}
