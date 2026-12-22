package dev.beyondlimits.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A compact, purely cosmetic profile selector. The selected profile is stored
 * in the block state, so it is saved with the world automatically.
 */
public final class EffectConsoleBlock extends Block {
    public static final IntegerProperty PROFILE = IntegerProperty.create("profile", 0, 2);

    private static final String[] PROFILE_KEYS = {
            "subtle", "standard", "cinematic"
    };

    public EffectConsoleBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PROFILE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PROFILE);
    }

    @Override
    protected InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        int next = (state.getValue(PROFILE) + 1) % PROFILE_KEYS.length;
        level.setBlock(pos, state.setValue(PROFILE, next), Block.UPDATE_ALL);
        player.displayClientMessage(
                Component.translatable("message.beyondlimits.profile." + PROFILE_KEYS[next]),
                true
        );
        return InteractionResult.SUCCESS;
    }
}
