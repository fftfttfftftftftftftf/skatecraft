package com.skatecraft.world;

import com.skatecraft.Skatecraft;
import com.skatecraft.block.RampBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The whole skate park, built in code (no structure file): a flat 33x33 smooth-stone pad
 * with ramps, grind rails, lamp posts, a fence ring, and the iron mountain with the
 * Skate Altar on top in the middle.
 */
public class SkateParkPiece extends StructurePiece {
    private static final int RADIUS = 16;
    private static final int DEPTH = 5;
    private static final int CLEAR_HEIGHT = 12;

    private final int cx, cy, cz;

    public SkateParkPiece(BlockPos center) {
        super(Skatecraft.SKATE_PARK_PIECE, 0, new BoundingBox(
                center.getX() - RADIUS, center.getY() - DEPTH, center.getZ() - RADIUS,
                center.getX() + RADIUS, center.getY() + CLEAR_HEIGHT, center.getZ() + RADIUS));
        this.cx = center.getX();
        this.cy = center.getY();
        this.cz = center.getZ();
    }

    public SkateParkPiece(CompoundTag tag) {
        super(Skatecraft.SKATE_PARK_PIECE, tag);
        this.cx = tag.getIntOr("CX", 0);
        this.cy = tag.getIntOr("CY", 0);
        this.cz = tag.getIntOr("CZ", 0);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("CX", cx);
        tag.putInt("CY", cy);
        tag.putInt("CZ", cz);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        // 1. Foundation, floor and cleared air above.
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                for (int dy = -DEPTH; dy < 0; dy++) set(level, chunkBox, dx, dy, dz, Blocks.STONE.defaultBlockState());
                boolean stripe = (dx + dz) % 8 == 0;
                set(level, chunkBox, dx, 0, dz, (stripe ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE).defaultBlockState());
                for (int dy = 1; dy <= CLEAR_HEIGHT; dy++) set(level, chunkBox, dx, dy, dz, Blocks.AIR.defaultBlockState());
            }
        }

        // 2. Fence ring with four gaps as entrances.
        BlockState fence = Blocks.SPRUCE_FENCE.defaultBlockState();
        for (int i = -RADIUS; i <= RADIUS; i++) {
            if (Math.abs(i) <= 1) continue; // entrance gaps in the middle of each side
            set(level, chunkBox, i, 1, -RADIUS, connected(fence, Direction.Axis.X, i, -RADIUS));
            set(level, chunkBox, i, 1, RADIUS, connected(fence, Direction.Axis.X, i, RADIUS));
            set(level, chunkBox, -RADIUS, 1, i, connected(fence, Direction.Axis.Z, -RADIUS, i));
            set(level, chunkBox, RADIUS, 1, i, connected(fence, Direction.Axis.Z, RADIUS, i));
        }

        // 3. The iron mountain: 7x7, 5x5, 3x3 iron steps with the altar on top.
        int[] sizes = {3, 2, 1};
        for (int layer = 0; layer < sizes.length; layer++) {
            int r = sizes[layer];
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                set(level, chunkBox, dx, 1 + layer, dz, Blocks.IRON_BLOCK.defaultBlockState());
            }
        }
        set(level, chunkBox, 0, 4, 0, Skatecraft.SKATE_ALTAR.defaultBlockState());

        // 4. Launch ramps on all four sides, pointing away from the mountain.
        ramp(level, chunkBox, -4, -9, Direction.NORTH);
        ramp(level, chunkBox, 4, -9, Direction.NORTH);
        ramp(level, chunkBox, -4, 9, Direction.SOUTH);
        ramp(level, chunkBox, 4, 9, Direction.SOUTH);
        ramp(level, chunkBox, 9, -4, Direction.EAST);
        ramp(level, chunkBox, 9, 4, Direction.EAST);
        ramp(level, chunkBox, -9, -4, Direction.WEST);
        ramp(level, chunkBox, -9, 4, Direction.WEST);

        // 5. Grind rails (fences on a stone-brick curb) in the four corners.
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            int min = Math.min(sx * 7, sx * 13), max = Math.max(sx * 7, sx * 13);
            for (int dx = min; dx <= max; dx++) {
                set(level, chunkBox, dx, 1, sz * 12, Blocks.STONE_BRICKS.defaultBlockState());
                set(level, chunkBox, dx, 2, sz * 12, railX(dx, min, max));
            }
        }

        // 6. Lamp posts by the entrances.
        for (int[] p : new int[][]{{2, -14}, {-2, -14}, {2, 14}, {-2, 14}, {14, 2}, {14, -2}, {-14, 2}, {-14, -2}}) {
            set(level, chunkBox, p[0], 1, p[1], Blocks.SPRUCE_FENCE.defaultBlockState());
            set(level, chunkBox, p[0], 2, p[1], Blocks.SPRUCE_FENCE.defaultBlockState());
            set(level, chunkBox, p[0], 3, p[1], Blocks.LANTERN.defaultBlockState());
        }
    }

    private void set(WorldGenLevel level, BoundingBox chunkBox, int dx, int dy, int dz, BlockState state) {
        BlockPos pos = new BlockPos(cx + dx, cy + dy, cz + dz);
        if (chunkBox.isInside(pos)) level.setBlock(pos, state, 2);
    }

    /** Two-block ramp: FOOT at (dx,dz), HEAD one block further toward 'up'. */
    private void ramp(WorldGenLevel level, BoundingBox chunkBox, int dx, int dz, Direction up) {
        BlockState base = Skatecraft.RAMP.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, up);
        set(level, chunkBox, dx, 1, dz, base.setValue(RampBlock.PART, BedPart.FOOT));
        set(level, chunkBox, dx + up.getStepX(), 1, dz + up.getStepZ(), base.setValue(RampBlock.PART, BedPart.HEAD));
    }

    /** A fence piece in an east-west rail; the ends only connect inward. */
    private static BlockState railX(int dx, int min, int max) {
        return Blocks.OAK_FENCE.defaultBlockState()
                .setValue(CrossCollisionBlock.WEST, dx > min)
                .setValue(CrossCollisionBlock.EAST, dx < max);
    }

    private static BlockState connected(BlockState fence, Direction.Axis axis, int x, int z) {
        if (axis == Direction.Axis.X) {
            return fence.setValue(CrossCollisionBlock.EAST, x < RADIUS && x != -2).setValue(CrossCollisionBlock.WEST, x > -RADIUS && x != 2);
        }
        return fence.setValue(CrossCollisionBlock.SOUTH, z < RADIUS && z != -2).setValue(CrossCollisionBlock.NORTH, z > -RADIUS && z != 2);
    }
}
