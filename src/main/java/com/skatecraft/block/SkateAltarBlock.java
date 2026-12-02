package com.skatecraft.block;

import com.mojang.serialization.MapCodec;
import com.skatecraft.Skatecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Sits on top of the skate park's iron mountain. Use a Hyperheart on it to start the trial. */
public class SkateAltarBlock extends BaseEntityBlock {
    public static final MapCodec<SkateAltarBlock> CODEC = simpleCodec(SkateAltarBlock::new);

    public SkateAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SkateTrialBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, Skatecraft.TRIAL_BLOCK_ENTITY,
                (lvl, pos, st, trial) -> trial.serverTick((ServerLevel) lvl));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Skatecraft.HYPERHEART_ITEM)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof SkateTrialBlockEntity trial) {
            if (trial.isRunning()) {
                player.displayClientMessage(Component.literal("The trial is already underway!"), true);
                return InteractionResult.FAIL;
            }
            stack.consume(1, player);
            trial.start(serverLevel);
        }
        return InteractionResult.SUCCESS;
    }
}
