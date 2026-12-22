package dev.beyondlimits.registry;

import dev.beyondlimits.BeyondLimits;
import dev.beyondlimits.block.EffectConsoleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(BeyondLimits.MOD_ID);

    public static final DeferredBlock<Block> REINFORCED_CASING =
            BLOCKS.registerSimpleBlock(
                    "reinforced_casing",
                    BlockBehaviour.Properties.of()
                            .strength(3.5F, 6.0F)
                            .requiresCorrectToolForDrops()
            );

    public static final DeferredBlock<EffectConsoleBlock> EFFECT_CONSOLE =
            BLOCKS.registerBlock(
                    "effect_console",
                    EffectConsoleBlock::new,
                    BlockBehaviour.Properties.of().strength(3.0F, 6.0F)
            );

    private ModBlocks() {
    }
}
