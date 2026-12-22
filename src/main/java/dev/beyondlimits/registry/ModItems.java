package dev.beyondlimits.registry;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.item.SurveyorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(BeyondLimits.MOD_ID);

    public static final DeferredItem<BlockItem> REINFORCED_CASING =
            ITEMS.register("reinforced_casing",
                    () -> new BlockItem(
                            ModBlocks.REINFORCED_CASING.get(),
                            new Item.Properties()
                    ));

    public static final DeferredItem<BlockItem> EFFECT_CONSOLE =
            ITEMS.register("effect_console",
                    () -> new BlockItem(
                            ModBlocks.EFFECT_CONSOLE.get(),
                            new Item.Properties()
                    ));

    public static final DeferredItem<SurveyorItem> SURVEYOR =
            ITEMS.register("surveyor",
                    () -> new SurveyorItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}
