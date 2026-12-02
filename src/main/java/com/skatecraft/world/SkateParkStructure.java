package com.skatecraft.world;

import com.mojang.serialization.MapCodec;
import com.skatecraft.Skatecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * A skate park next to a village. Its structure set uses the exact same placement grid
 * as villages, so every village candidate spot also gets a skate park about 5 chunks to
 * one side (if that spot is in a village biome too).
 */
public class SkateParkStructure extends Structure {
    public static final MapCodec<SkateParkStructure> CODEC = simpleCodec(SkateParkStructure::new);
    private static final int OFFSET_FROM_VILLAGE = 80; // blocks

    public SkateParkStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int dir = context.random().nextInt(4);
        int x = chunk.getMiddleBlockX() + (dir == 0 ? OFFSET_FROM_VILLAGE : dir == 1 ? -OFFSET_FROM_VILLAGE : 0);
        int z = chunk.getMiddleBlockZ() + (dir == 2 ? OFFSET_FROM_VILLAGE : dir == 3 ? -OFFSET_FROM_VILLAGE : 0);
        int y = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
        // Skip spots in water or ridiculous terrain.
        if (y <= context.chunkGenerator().getSeaLevel()) return Optional.empty();
        BlockPos center = new BlockPos(x, y, z);
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new SkateParkPiece(center))));
    }

    @Override
    public StructureType<?> type() {
        return Skatecraft.SKATE_PARK_TYPE;
    }
}
