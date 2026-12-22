package dev.beyondlimits.registry;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.menu.EffectConsoleMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, BeyondLimits.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<EffectConsoleMenu>> EFFECT_CONSOLE =
            MENUS.register("effect_console", () ->
                    IMenuTypeExtension.create((windowId, inventory, data) ->
                            new EffectConsoleMenu(windowId, inventory, data.readBlockPos())));

    private ModMenus() {
    }
}
