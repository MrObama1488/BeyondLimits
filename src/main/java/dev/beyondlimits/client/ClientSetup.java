package dev.beyondlimits.client;

import dev.beyondlimits.registry.ModMenus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class ClientSetup {
    private ClientSetup() {
    }

    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.EFFECT_CONSOLE.get(), EffectConsoleScreen::new);
    }
}
