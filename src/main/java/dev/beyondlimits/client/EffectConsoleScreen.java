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
        imageHeight = 184;
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < PROFILE_KEYS.length; i++) {
            final int profile = i;
            Component label = Component.translatable("menu.beyondlimits.effect_console." + PROFILE_KEYS[i]);
            addRenderableWidget(Button.builder(label, button ->
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, profile))
                    .bounds(leftPos + 28, topPos + 72 + i * 27, 204, 20)
                    .build());
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xEE101820);
        graphics.fill(leftPos + 5, topPos + 5, leftPos + imageWidth - 5, topPos + 34, 0xFF243746);
        graphics.fill(leftPos + 12, topPos + 42, leftPos + imageWidth - 12, topPos + 63, 0xFF182630);
        graphics.fill(leftPos + 12, topPos + 164, leftPos + imageWidth - 12, topPos + 165, 0xFF405766);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 14, 14, 0xFFFFFFFF, false);
        graphics.drawString(font,
                Component.translatable("menu.beyondlimits.effect_console.description"),
                14, 47, 0xFFB7C8D2, false);
        Component selected = Component.translatable(
                "menu.beyondlimits.effect_console.selected",
                Component.translatable("menu.beyondlimits.effect_console." + PROFILE_KEYS[menu.getProfile()])
        );
        graphics.drawString(font, selected, 14, 171, 0xFFE7F0F5, false);
    }
}
