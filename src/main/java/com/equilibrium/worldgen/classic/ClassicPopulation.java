package com.equilibrium.worldgen.classic;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.LakeFeature;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraft.world.gen.stateprovider.BlockStateProvider;

final class ClassicPopulation {
    private static final RegistryKey<PlacedFeature> ORES = RegistryKey.of(RegistryKeys.PLACED_FEATURE,
            Identifier.of("miteequilibrium", "classic_ores"));

    private ClassicPopulation() {
    }

    static void decorate(StructureWorldAccess region, Chunk chunk, ClassicChunkGenerator generator, ClassicWorld world) {
        BlockPos origin = chunk.getPos().getStartPos().withY(0);
        Random random = new CheckedRandom(world.seed());
        long dx = random.nextLong() / 2 * 2 + 1;
        long dz = random.nextLong() / 2 * 2 + 1;
        random.setSeed((chunk.getPos().x * dx + chunk.getPos().z * dz) ^ world.seed());
        // R196 在区块起点的东南方各偏移 16 格取样，矿层也用这个位置。湖泊、矿层和泉眼依次消耗同一个随机序列。
        ClassicBiome biome = generator.biomeAt(origin.getX() + 16, origin.getZ() + 16);
        lakes(region, generator, origin, random, biome);
        region.getRegistryManager().get(RegistryKeys.PLACED_FEATURE).entryOf(ORES).value()
                .generateUnregistered(region, generator, random, origin);
        springs(region, origin, random, world);
    }

    private static void lakes(StructureWorldAccess region, ClassicChunkGenerator generator, BlockPos origin,
                              Random random, ClassicBiome biome) {
        for (int attempt = 0; attempt < 4; attempt++) {
            if (random.nextInt(6) != 0) {
                continue;
            }
            int x = random.nextInt(16);
            int y = random.nextInt(128);
            int z = random.nextInt(16);
            for (int j = 1; j < attempt && y > 16; j++) {
                y = random.nextInt(y);
            }
            boolean deep = random.nextDouble() * 32 >= y - 16;
            if (!deep && (biome == ClassicBiome.DESERT || biome == ClassicBiome.DESERT_HILLS)) {
                continue;
            }
            boolean lava = deep && random.nextInt(20) != 0;
            // 现代湖泊从西北角向正方向扩展 16 格，结冰时还会查询边界外的群系。
            // 给 3×3 装饰区的东、南两侧各留四格余量。
            BlockPos pos = origin.add(x - 4, y, z - 4);
            while (pos.getY() > 5 && region.isAir(pos)) {
                pos = pos.down();
            }
            if (pos.getY() > 4) {
                LakeFeature.Config config = new LakeFeature.Config(BlockStateProvider.of(lava ? Blocks.LAVA : Blocks.WATER),
                        BlockStateProvider.of(lava ? Blocks.STONE : Blocks.AIR));
                Feature.LAKE.generateIfValid(config, region, generator, random, pos);
            }
        }
    }

    private static void springs(StructureWorldAccess region, BlockPos origin, Random random, ClassicWorld world) {
        ClassicCaveNetwork.Site[] sites = new ClassicCaveNetwork.Site[4];
        for (int i = 0; i < sites.length; i++) {
            sites[i] = world.caves().networks.at((origin.getX() >> 4) + (i & 1), (origin.getZ() >> 4) + (i >> 1));
        }
        for (int i = 0; i < 70; i++) {
            BlockPos pos = origin.add(8 + random.nextInt(16), random.nextInt(random.nextInt(120) + 8), 8 + random.nextInt(16));
            int index = ((pos.getX() - origin.getX()) >> 4) + 2 * ((pos.getZ() - origin.getZ()) >> 4);
            ClassicCaveNetwork.Site site = sites[index];
            if (site != null && ((!site.water() && !site.lava()) || random.nextFloat() < 0.67F)) {
                continue;
            }
            boolean lava = random.nextInt(32) + 16 >= pos.getY() && random.nextFloat() < 0.95F;
            if (site != null && !(lava ? site.lava() : site.water())) {
                continue;
            }
            if (!region.getBlockState(pos.up()).isOf(Blocks.STONE) || !region.getBlockState(pos.down()).isOf(Blocks.STONE)
                    || !(region.isAir(pos) || region.getBlockState(pos).isOf(Blocks.STONE))) {
                continue;
            }
            int stone = 0;
            int air = 0;
            for (Direction side : Direction.Type.HORIZONTAL) {
                BlockPos adjacent = pos.offset(side);
                if (region.isAir(adjacent)) {
                    air++;
                } else if (region.getBlockState(adjacent).isOf(Blocks.STONE)) {
                    stone++;
                }
            }
            if (stone == 3 && air == 1) {
                Block liquid = lava ? Blocks.LAVA : Blocks.WATER;
                region.setBlockState(pos, liquid.getDefaultState(), Block.NOTIFY_LISTENERS);
                region.scheduleFluidTick(pos, liquid.getDefaultState().getFluidState().getFluid(), 0);
            }
        }
    }
}
