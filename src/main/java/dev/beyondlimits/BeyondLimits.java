package dev.beyondlimits;

import dev.beyondlimits.registry.ModBlocks;
import dev.beyondlimits.registry.ModBlockEntities;
import dev.beyondlimits.registry.ModCreativeTabs;
import dev.beyondlimits.registry.ModItems;
import dev.beyondlimits.registry.ModMenus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(BeyondLimits.MOD_ID)
public final class BeyondLimits {
    public static final String MOD_ID = "beyondlimits";

    public BeyondLimits(IEventBus modEventBus) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
    }
}
