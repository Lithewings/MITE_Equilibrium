package com.equilibrium.worldgen.classic;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

// 沿用 Moderner Beta 的邻区块回放方式，普通洞穴和峡谷使用 R196 的起点、半径和概率。
final class ClassicCaves {
    private final long seed;
    private final long saltX;
    private final long saltZ;
    private final ClassicLayers layers;
    final ClassicCaveNetwork networks;
    private final int[] webOffsets = new int[32768];

    ClassicCaves(long seed, ClassicLayers layers) {
        this.seed = seed;
        this.networks = new ClassicCaveNetwork(seed, layers);
        this.layers = layers;
        Random random = new Random(seed);
        this.saltX = random.nextLong();
        this.saltZ = random.nextLong();
        random.setSeed(seed);
        for (int i = 0; i < this.webOffsets.length; i++) {
            this.webOffsets[i] = random.nextInt() & Integer.MAX_VALUE;
            random.nextInt();
            random.nextFloat();
            random.nextFloat();
            random.nextDouble();
        }
    }

    void carve(ChunkAccess chunk) {
        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;
        boolean ocean = this.layers.atBlock(cx * 16, cz * 16) == ClassicBiome.OCEAN;
        Random random = new Random(0);
        // 先重放相邻区块的隧道，再重放峡谷。每次只刻入当前区块，保留种子 1 的固定峡谷起点。
        for (int pass = 0; pass < (ocean ? 1 : 2); pass++) {
            for (int x = cx - 8; x <= cx + 8; x++) {
                for (int z = cz - 8; z <= cz + 8; z++) {
                    random.setSeed(this.seed ^ x * this.saltX ^ z * this.saltZ);
                    ClassicBiome biome = this.layers.atBlock(x * 16, z * 16);
                    if (pass == 0) {
                        this.tunnels(chunk, random, x, z, biome);
                    } else if (biome != ClassicBiome.OCEAN &&
                            (random.nextInt(100) == 0 || this.seed == 1 && x == -6 && z == 31)) {
                        this.ravine(chunk, random, x, z);
                    }
                }
            }
        }
        this.networks.carve(chunk);
        this.webs(chunk);
    }

    private void tunnels(ChunkAccess chunk, Random random, int cx, int cz, ClassicBiome biome) {
        float frequency = switch (biome) {
            case PLAINS, SWAMP -> 0.8F;
            case ICE_HILLS -> 1.2F;
            case HILLS -> 1.4F;
            default -> 1.0F;
        };
        if (random.nextInt((int) (15 / frequency)) != 0) {
            return;
        }
        int groups = (int) (random.nextInt(random.nextInt(random.nextInt(30) + 1) + 1) * frequency);
        for (int group = 0; group < groups; group++) {
            int x = cx * 16 + random.nextInt(16);
            int y = random.nextInt(random.nextInt(120) + 8);
            int z = cz * 16 + random.nextInt(16);
            int count = 1;
            if (random.nextInt(4) == 0) {
                this.trace(chunk, random.nextLong(), x, y, z, 1 + random.nextFloat() * 6, 0, 0, -1, 0, 0.5);
                count += random.nextInt(4);
            }
            for (int i = 0; i < count; i++) {
                float yaw = random.nextFloat() * 2 * Mth.PI;
                float pitch = (random.nextFloat() - 0.5F) / 4;
                float size = random.nextFloat() * 2 + random.nextFloat();
                int rarity = y > 23 && y < 33 ? 2 : 10;
                if (random.nextInt(rarity) == 0) {
                    size *= 1 + random.nextFloat() * random.nextFloat() * 3;
                    if (rarity == 2) {
                        size *= 1 + random.nextFloat() * 0.5F;
                    }
                } else if (y > 15 && y < 41 && random.nextInt(2) == 0) {
                    size *= 1 + random.nextFloat() * random.nextFloat() * 1.5F;
                }
                this.trace(chunk, random.nextLong(), x, y, z, size, yaw, pitch, 0, 0, 1);
            }
        }
    }

    private void ravine(ChunkAccess chunk, Random random, int cx, int cz) {
        int x = cx * 16 + random.nextInt(16);
        int y = random.nextInt(random.nextInt(40) + 8) + 20;
        int z = cz * 16 + random.nextInt(16);
        float yaw = random.nextFloat() * 2 * Mth.PI;
        float pitch = (random.nextFloat() - 0.5F) / 4;
        float width = (random.nextFloat() * 2 + random.nextFloat()) * 2;
        this.trace(chunk, random.nextLong(), x, y, z, width, yaw, pitch, 0, 0, 3);
    }

    private void trace(ChunkAccess chunk, long seed, double x, double y, double z, float width, float yaw, float pitch,
                       int step, int length, double aspect) {
        Random random = new Random(seed);
        boolean canyon = aspect == 3;
        boolean room = step == -1;
        if (length == 0) {
            length = 112 - random.nextInt(28);
        }
        if (room) {
            step = length / 2;
        }
        int fork = canyon ? -1 : random.nextInt(length / 2) + length / 4;
        boolean steep = !canyon && random.nextInt(6) == 0;
        float[] profile = canyon ? ravineProfile(random) : null;
        float yawChange = 0;
        float pitchChange = 0;
        for (; step < length; step++) {
            double radius = 1.5 + Mth.sin(step * Mth.PI / length) * width;
            double height = radius * aspect;
            if (canyon) {
                radius *= 0.75 + random.nextFloat() * 0.25;
                height *= 0.75 + random.nextFloat() * 0.25;
            }
            x += Mth.cos(yaw) * Mth.cos(pitch);
            y += Mth.sin(pitch);
            z += Mth.sin(yaw) * Mth.cos(pitch);
            pitch *= steep ? 0.92F : 0.7F;
            pitch += pitchChange * (canyon ? 0.05F : 0.1F);
            yaw += yawChange * (canyon ? 0.05F : 0.1F);
            pitchChange *= canyon ? 0.8F : 0.9F;
            yawChange *= canyon ? 0.5F : 0.75F;
            pitchChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2;
            yawChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4;
            if (!room && step == fork && width > 1) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    this.trace(chunk, random.nextLong(), x, y, z, random.nextFloat() * 0.5F + 0.5F,
                            yaw + sign * Mth.HALF_PI, pitch / 3, step, length, 1);
                }
                return;
            }
            if (!room && random.nextInt(4) == 0) {
                continue;
            }
            double dx = x - chunk.getPos().getMiddleBlockX();
            double dz = z - chunk.getPos().getMiddleBlockZ();
            if (dx * dx + dz * dz > (length - step) * (length - step) + (width + 18) * (width + 18)) {
                return;
            }
            if (Math.abs(dx) <= 16 + 2 * radius && Math.abs(dz) <= 16 + 2 * radius
                    && this.cut(chunk, x, y, z, radius, height, profile) && room) {
                return;
            }
        }
    }

    private static float[] ravineProfile(Random random) {
        float[] weights = new float[128];
        float width = 1;
        for (int y = 0; y < 128; y++) {
            if (y == 0 || random.nextInt(3) == 0) {
                width = 1 + random.nextFloat() * random.nextFloat();
            }
            weights[y] = width * width;
        }
        return weights;
    }

    private boolean cut(ChunkAccess chunk, double cx, double cy, double cz, double width, double height, float[] profile) {
        int x0 = Math.max(chunk.getPos().getMinBlockX(), Mth.floor(cx - width) - 1);
        int z0 = Math.max(chunk.getPos().getMinBlockZ(), Mth.floor(cz - width) - 1);
        int x1 = Math.min(chunk.getPos().getMaxBlockX(), Mth.floor(cx + width));
        int z1 = Math.min(chunk.getPos().getMaxBlockZ(), Mth.floor(cz + width));
        int bottom = Math.max(1, Mth.floor(cy - height) - 1);
        int top = Math.min(120, Mth.floor(cy + height) + 1);
        if (bottom >= top || x0 > x1 || z0 > z1) {
            return false;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        // 旧版只检查包围盒外壳，避开水体。
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                for (int y = top + 1; y >= bottom - 1; y -= edge ? 1 : top - bottom + 2) {
                    if (chunk.getBlockState(pos.set(x, y, z)).is(Blocks.WATER)) {
                        return false;
                    }
                }
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double dx = (x + 0.5 - cx) / width;
                double dz = (z + 0.5 - cz) / width;
                double radial = dx * dx + dz * dz;
                if (radial >= 1) {
                    continue;
                }
                boolean grass = false;
                for (int y = top; y > bottom; y--) {
                    // 旧版按下方一格的中心判定，写入数组中的实际位置是 y。
                    double dy = (y - 0.5 - cy) / height;
                    boolean inside = profile == null ? dy > -0.7 && radial + dy * dy < 1
                            : radial * profile[y - 1] + dy * dy / 6 < 1;
                    if (!inside) {
                        continue;
                    }
                    Block block = chunk.getBlockState(pos.set(x, y, z)).getBlock();
                    if (block != Blocks.STONE && block != Blocks.DIRT && block != Blocks.GRASS_BLOCK
                            && block != Blocks.SAND && block != Blocks.SANDSTONE) {
                        continue;
                    }
                    grass |= block == Blocks.GRASS_BLOCK;
                    if (y > 10 && chunk.getBlockState(pos.above()).is(Blocks.SAND)) {
                        int scan = y + 1;
                        while (scan < 128 && chunk.getBlockState(pos.set(x, scan, z)).is(Blocks.SAND)) {
                            scan++;
                        }
                        if (chunk.getBlockState(pos.set(x, scan, z)).is(Blocks.WATER)) {
                            break;
                        }
                        chunk.setBlockState(pos.set(x, y + 1, z), Blocks.SANDSTONE.defaultBlockState(), false);
                    }
                    chunk.setBlockState(pos.set(x, y, z), (y <= 10 ? Blocks.LAVA : Blocks.AIR).defaultBlockState(), false);
                    if (grass && y > 10 && chunk.getBlockState(pos.below()).is(Blocks.DIRT)) {
                        Block surface = this.layers.atBlock(x, z).sandy() ? Blocks.SAND : Blocks.GRASS_BLOCK;
                        chunk.setBlockState(pos.below(), surface.defaultBlockState(), false);
                    }
                }
            }
        }
        return true;
    }

    private void webs(ChunkAccess chunk) {
        int index = ClassicSurface.chunkRandom(chunk).nextInt();
        int startX = chunk.getPos().getMinBlockX();
        int startZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0, attempts = 0; i < 128 && attempts < this.webOffsets.length; i++, attempts++) {
            int x = startX + 1 + this.webOffsets[++index & 32767] % 14;
            int y = 1 + this.webOffsets[++index & 32767] % 126;
            int z = startZ + 1 + this.webOffsets[++index & 32767] % 14;
            pos.set(x, y, z);
            if (!chunk.getBlockState(pos).isAir() || chunk.getBlockState(pos.below()).is(Blocks.LAVA)) {
                continue;
            }
            int adjacent = 0;
            boolean stone = false;
            for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                Block block = chunk.getBlockState(pos.relative(direction)).getBlock();
                adjacent += block == Blocks.AIR ? 0 : 1;
                stone |= block == Blocks.STONE;
            }
            if (stone && adjacent >= 4) {
                chunk.setBlockState(pos, Blocks.COBWEB.defaultBlockState(), false);
                i -= 512;
            }
        }
    }
}
