package com.skatecraft.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A two-block launch ramp placed like a bed: rises one full block over two blocks.
 * FACING is the uphill direction (away from the player who placed it).
 * PART=FOOT is the low half (0 to 0.5 high), PART=HEAD is the high half (0.5 to 1).
 * Collision is 8 tiny steps per block that the board rolls up smoothly.
 */
public class RampBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<RampBlock> CODEC = simpleCodec(RampBlock::new);
    public static final EnumProperty<BedPart> PART = net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART;
    private static final int STEPS = 8;
    private static final Map<Direction, VoxelShape> FOOT_SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> HEAD_SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            FOOT_SHAPES.put(facing, buildShape(facing, 0));
            HEAD_SHAPES.put(facing, buildShape(facing, 8));
        }
    }

    private static VoxelShape buildShape(Direction facing, int baseHeight) {
        VoxelShape shape = Shapes.empty();
        for (int i = 0; i < STEPS; i++) {
            double near = i * 2, far = i * 2 + 2, height = baseHeight + i + 1;
            VoxelShape step = switch (facing) {
                case NORTH -> Block.box(0, 0, 16 - far, 16, height, 16 - near);
                case SOUTH -> Block.box(0, 0, near, 16, height, far);
                case EAST -> Block.box(near, 0, 0, far, height, 16);
                default -> Block.box(16 - far, 0, 0, 16 - near, height, 16); // WEST
            };
            shape = Shapes.or(shape, step);
        }
        return shape.optimize();
    }

    public RampBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.FOOT));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** Direction from this half to the other half. */
    private static Direction toOtherHalf(BlockState state) {
        Direction up = state.getValue(FACING);
        return state.getValue(PART) == BedPart.FOOT ? up : up.getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection();
        BlockPos headPos = ctx.getClickedPos().relative(facing);
        Level level = ctx.getLevel();
        if (!level.getBlockState(headPos).canBeReplaced(ctx) || !level.getWorldBorder().isWithinBounds(headPos)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, BedPart.FOOT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            BlockPos headPos = pos.relative(state.getValue(FACING));
            level.setBlock(headPos, state.setValue(PART, BedPart.HEAD), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction == toOtherHalf(state)) {
            boolean partnerOk = neighbor.is(this) && neighbor.getValue(PART) != state.getValue(PART)
                    && neighbor.getValue(FACING) == state.getValue(FACING);
            if (!partnerOk) return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == BedPart.FOOT ? FOOT_SHAPES.get(facing) : HEAD_SHAPES.get(facing);
    }
}
