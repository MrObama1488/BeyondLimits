package dev.beyondlimits;

import dev.beyondlimits.client.ClientSetup;
import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.registry.ModCreativeTabs;
import dev.beyondlimits.registry.ModItems;
import dev.beyondlimits.registry.ModMenus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(BeyondLimits.MOD_ID)
public final class BeyondLimits {
    public static final String MOD_ID = "beyondlimits";

    public BeyondLimits(IEventBus modEventBus) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            modEventBus.addListener(ClientSetup::registerScreens);
        }
    }
}
