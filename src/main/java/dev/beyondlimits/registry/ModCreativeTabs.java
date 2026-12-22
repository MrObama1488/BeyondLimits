package dev.beyondlimits.registry;

import dev.beyondlimits.BeyondLimits;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BeyondLimits.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN =
            CREATIVE_MODE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.beyondlimits"))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon(() -> ModItems.REINFORCED_CASING.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.REINFORCED_CASING.get());
                        output.accept(ModItems.SURVEYOR.get());
                        output.accept(ModItems.EFFECT_CONSOLE.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
