package dev.beyondlimits.registry;

import dev.beyondlimits.BeyondLimits;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(BeyondLimits.MOD_ID);

    public static final DeferredItem<BlockItem> REINFORCED_CASING =
            ITEMS.register("reinforced_casing",
                    () -> new BlockItem(
                            ModBlocks.REINFORCED_CASING.get(),
                            new net.minecraft.world.item.Item.Properties()
                    ));

    private ModItems() {
    }
}
