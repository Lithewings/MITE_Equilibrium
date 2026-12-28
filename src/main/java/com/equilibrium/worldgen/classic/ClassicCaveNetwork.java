package com.equilibrium.worldgen.classic;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.LinkedHashMap;
import java.util.Random;

// 一座洞网覆盖 4×4 个区块。所有区块共用同一份只读掩码，避免边界断裂。
final class ClassicCaveNetwork {
    record Site(int x, int z, long seed, boolean legacy, boolean mycelium, boolean water, boolean lava) {
    }

    private final long seed;
    private final long saltX;
    private final long saltZ;
    private final ClassicLayers layers;
    private final LinkedHashMap<Site, ClassicCavernMask> masks = new LinkedHashMap<>();

    ClassicCaveNetwork(long seed, ClassicLayers layers) {
        this.seed = seed;
        this.layers = layers;
        Random random = new Random(seed);
        this.saltX = random.nextLong();
        this.saltZ = random.nextLong();
    }

    Site at(int cx, int cz) {
        if (this.ocean(cx, cz)) {
            return null;
        }
        for (int x = cx - 3; x <= cx; x++) {
            for (int z = cz - 3; z <= cz; z++) {
                Site site = this.origin(x, z);
                if (site != null) {
                    return site;
                }
            }
        }
        return null;
    }

    private boolean ocean(int x, int z) {
        return this.layers.atBlock(x * 16, z * 16) == ClassicBiome.OCEAN;
    }

    private Site origin(int x, int z) {
        // R196 的种子 1 在区块 (-14, 29) 保留菌丝洞网，优先于出生区 1000 格限制。
        if (this.seed == 1 && x == -14 && z == 29 && !this.ocean(x, z)) {
            return new Site(x, z, 2375913967323326907L, true, true, false, false);
        }
        long distanceSquared = ((long) x * x + (long) z * z) * 256;
        if (distanceSquared < 1000 * 1000) {
            return null;
        }
        Random random = new Random(this.seed ^ this.saltX * x ^ this.saltZ * z);
        if (random.nextInt(200) != 0 || this.ocean(x, z)) {
            return null;
        }
        for (int dx = 1; dx < 4; dx++) {
            for (int dz = 1; dz < 4; dz++) {
                if (this.ocean(x + dx, z + dz) || this.origin(x + dx, z + dz) != null) {
                    return null;
                }
            }
        }
        boolean mycelium = distanceSquared >= 1500 * 1500 && random.nextInt(8) == 0;
        return new Site(x, z, random.nextLong(), false, mycelium,
                !mycelium && random.nextInt(3) != 0, !mycelium && random.nextInt(3) != 0);
    }

    private synchronized ClassicCavernMask mask(Site site) {
        ClassicCavernMask mask = this.masks.computeIfAbsent(site, ClassicCavernMask::new);
        if (this.masks.size() > 8) {
            this.masks.pollFirstEntry();
        }
        return mask;
    }

    void carve(ChunkAccess chunk) {
        Site site = this.at(chunk.getPos().x, chunk.getPos().z);
        if (site == null) {
            return;
        }
        ClassicCavernMask mask = this.mask(site);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
            for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                int u = x - site.x * 16;
                int v = z - site.z * 16;
                boolean ceiling = true;
                for (int y = 47; y >= 0; y--) {
                    if (!mask.open(u, y, v)) {
                        continue;
                    }
                    pos.set(x, y + 8, z);
                    if (ceiling && chunk.getBlockState(pos.above()).getBlock() instanceof FallingBlock falling) {
                        Block support = chunk.getBlockState(pos.above(2)).is(Blocks.WATER) ? Blocks.STONE
                                : falling == Blocks.SAND ? Blocks.SANDSTONE : Blocks.DIRT;
                        chunk.setBlockState(pos.above(), support.defaultBlockState(), false);
                    }
                    ceiling = false;
                    Block fill = Blocks.AIR;
                    if (site.mycelium && y > 0 && y < Math.min(47, mask.bottom() + 6) && !mask.open(u, y - 1, v)) {
                        fill = chunk.getBlockState(pos.above()).isAir() ? Blocks.MYCELIUM : Blocks.DIRT;
                        chunk.setBlockState(pos.below(), Blocks.DIRT.defaultBlockState(), false);
                    }
                    chunk.setBlockState(pos, fill.defaultBlockState(), false);
                }
            }
        }
    }
}
