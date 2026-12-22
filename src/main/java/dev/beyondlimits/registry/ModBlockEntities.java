package dev.beyondlimits.registry;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.block.entity.EffectConsoleBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BeyondLimits.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EffectConsoleBlockEntity>> EFFECT_CONSOLE =
            BLOCK_ENTITY_TYPES.register("effect_console",
                    () -> BlockEntityType.Builder.of(
                            EffectConsoleBlockEntity::new,
                            ModBlocks.EFFECT_CONSOLE.get()
                    ).build(null));

    private ModBlockEntities() {
    }
}
