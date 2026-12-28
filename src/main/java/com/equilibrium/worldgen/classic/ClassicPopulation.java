package com.equilibrium.worldgen.classic;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

final class ClassicPopulation {
    private static final ResourceKey<PlacedFeature> ORES = ResourceKey.create(Registries.PLACED_FEATURE,
            ResourceLocation.fromNamespaceAndPath("miteequilibrium", "classic_ores"));

    private ClassicPopulation() {
    }

    static void decorate(WorldGenLevel region, ChunkAccess chunk, ClassicChunkGenerator generator, ClassicWorld world) {
        BlockPos origin = chunk.getPos().getWorldPosition();
        RandomSource random = new LegacyRandomSource(world.seed());
        long dx = random.nextLong() / 2 * 2 + 1;
        long dz = random.nextLong() / 2 * 2 + 1;
        random.setSeed((chunk.getPos().x * dx + chunk.getPos().z * dz) ^ world.seed());
        // R196 在区块起点的东南方各偏移 16 格取样，矿层也用这个位置。湖泊、矿层和泉眼依次消耗同一个随机序列。
        ClassicBiome biome = generator.biomeAt(origin.getX() + 16, origin.getZ() + 16);
        lakes(region, generator, origin, random, biome);
        region.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(ORES)
                .place(region, generator, random, origin);
        springs(region, origin, random, world);
    }

    private static void lakes(WorldGenLevel region, ClassicChunkGenerator generator, BlockPos origin,
                              RandomSource random, ClassicBiome biome) {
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
            BlockPos pos = origin.offset(x - 4, y, z - 4);
            while (pos.getY() > 5 && region.isEmptyBlock(pos)) {
                pos = pos.below();
            }
            if (pos.getY() > 4) {
                LakeFeature.Configuration config = new LakeFeature.Configuration(BlockStateProvider.simple(lava ? Blocks.LAVA : Blocks.WATER),
                        BlockStateProvider.simple(lava ? Blocks.STONE : Blocks.AIR));
                Feature.LAKE.place(config, region, generator, random, pos);
            }
        }
    }

    private static void springs(WorldGenLevel region, BlockPos origin, RandomSource random, ClassicWorld world) {
        ClassicCaveNetwork.Site[] sites = new ClassicCaveNetwork.Site[4];
        for (int i = 0; i < sites.length; i++) {
            sites[i] = world.caves().networks.at((origin.getX() >> 4) + (i & 1), (origin.getZ() >> 4) + (i >> 1));
        }
        for (int i = 0; i < 70; i++) {
            BlockPos pos = origin.offset(8 + random.nextInt(16), random.nextInt(random.nextInt(120) + 8), 8 + random.nextInt(16));
            int index = ((pos.getX() - origin.getX()) >> 4) + 2 * ((pos.getZ() - origin.getZ()) >> 4);
            ClassicCaveNetwork.Site site = sites[index];
            if (site != null && ((!site.water() && !site.lava()) || random.nextFloat() < 0.67F)) {
                continue;
            }
            boolean lava = random.nextInt(32) + 16 >= pos.getY() && random.nextFloat() < 0.95F;
            if (site != null && !(lava ? site.lava() : site.water())) {
                continue;
            }
            if (!region.getBlockState(pos.above()).is(Blocks.STONE) || !region.getBlockState(pos.below()).is(Blocks.STONE)
                    || !(region.isEmptyBlock(pos) || region.getBlockState(pos).is(Blocks.STONE))) {
                continue;
            }
            int stone = 0;
            int air = 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos adjacent = pos.relative(side);
                if (region.isEmptyBlock(adjacent)) {
                    air++;
                } else if (region.getBlockState(adjacent).is(Blocks.STONE)) {
                    stone++;
                }
            }
            if (stone == 3 && air == 1) {
                Block liquid = lava ? Blocks.LAVA : Blocks.WATER;
                region.setBlock(pos, liquid.defaultBlockState(), Block.UPDATE_CLIENTS);
                region.scheduleTick(pos, liquid.defaultBlockState().getFluidState().getType(), 0);
            }
        }
    }
}
