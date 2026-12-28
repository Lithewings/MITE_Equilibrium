package com.equilibrium.worldgen.classic;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

// 复用 Moderner Beta 的逐列覆土流程，采用 R196 的三组裸岩噪声。
record ClassicSurface(ClassicLayers layers, PerlinOctaveNoise stone, PerlinOctaveNoise detail) {
    static Random chunkRandom(ChunkAccess chunk) {
        return new Random(chunk.getPos().x * 341873128712L + chunk.getPos().z * 132897987541L);
    }

    void build(ChunkAccess chunk) {
        Random random = chunkRandom(chunk);
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = z0; z < z0 + 16; z++) {
            for (int x = x0; x < x0 + 16; x++) {
                ClassicBiome biome = this.layers.atBlock(x, z);
                double depth = this.stone.sampleXZ(x, z, 0.0625) / 3.0 + 2.5;
                Block surface = biome.sandy() ? Blocks.SAND : Blocks.GRASS_BLOCK;
                Block fill = biome.sandy() ? Blocks.SAND : Blocks.DIRT;
                int left = -1;
                for (int y = 127; y >= 0; y--) {
                    pos.set(x, y, z);
                    if (y <= random.nextInt(5)) {
                        chunk.setBlockState(pos, Blocks.BEDROCK.defaultBlockState(), false);
                        continue;
                    }
                    BlockState current = chunk.getBlockState(pos);
                    if (current.isAir()) {
                        left = -1;
                    } else if (current.is(Blocks.STONE)) {
                        if (left == -1) {
                            left = (int) depth;
                            Block top = surface;
                            if (left <= 0) {
                                top = this.exposed(x, y, z, depth, surface, biome);
                                fill = Blocks.STONE;
                            } else if (y >= 59 && y <= 64) {
                                fill = biome.sandy() ? Blocks.SAND : Blocks.DIRT;
                            }
                            chunk.setBlockState(pos, (y >= 62 ? top : fill).defaultBlockState(), false);
                        } else if (left > 0) {
                            chunk.setBlockState(pos, fill.defaultBlockState(), false);
                            if (--left == 0 && fill == Blocks.SAND) {
                                left = random.nextInt(4);
                                fill = Blocks.SANDSTONE;
                            }
                        }
                    }
                }
            }
        }
    }

    private Block exposed(int x, int y, int z, double depth, Block top, ClassicBiome biome) {
        if (y < ClassicChunkGenerator.SEA) {
            return biome.freezes() ? Blocks.ICE : Blocks.WATER;
        }
        int threshold = (int) (this.stone.sampleXZ(x, z, 0.5) / 3.0 + 1.0);
        if (depth >= 0.25 && (threshold <= 0 || depth > 0.95)) {
            return top;
        }
        return depth > 0.7 && this.detail.sampleXZ(x, z, 1.0) < 1.0 ? Blocks.STONE : Blocks.AIR;
    }
}
