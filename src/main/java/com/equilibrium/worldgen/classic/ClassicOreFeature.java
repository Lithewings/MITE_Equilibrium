package com.equilibrium.worldgen.classic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

import java.util.List;

// 一个配置条目对应一类矿层，使用 1.21.1 的 Feature 接口和区块随机数。
public final class ClassicOreFeature extends Feature<ClassicOreFeature.Config> {
    public ClassicOreFeature() {
        super(Config.CODEC);
    }

    public enum Distribution implements StringRepresentable {
        HIGH, LOW, COPPER, CENTER, HILLS;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }

        float sample(RandomSource random) {
            if (this == COPPER && random.nextBoolean()) {
                return 0.4F + random.nextFloat() * 0.6F;
            }
            float a = random.nextFloat();
            float b = random.nextFloat();
            return switch (this) {
                case HIGH -> Math.max(a, b);
                case LOW, COPPER -> Math.min(a, b);
                case CENTER -> (a + b) * 0.5F;
                case HILLS -> a;
            };
        }
    }

    public record Layer(Block block, int min, int max, int rolls, int size, Distribution distribution, boolean depthBonus) {
        static final Codec<Layer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(Layer::block),
                Codec.intRange(0, 255).fieldOf("min_y").forGetter(Layer::min),
                Codec.intRange(0, 255).fieldOf("max_y").forGetter(Layer::max),
                Codec.intRange(0, 4096).fieldOf("rolls").forGetter(Layer::rolls),
                Codec.intRange(1, 32).fieldOf("size").forGetter(Layer::size),
                StringRepresentable.fromEnum(Distribution::values).fieldOf("distribution").forGetter(Layer::distribution),
                Codec.BOOL.optionalFieldOf("depth_bonus", false).forGetter(Layer::depthBonus)
        ).apply(instance, Layer::new));

        public Layer {
            if (min > max || block == Blocks.STONE) {
                throw new IllegalArgumentException("Invalid classic ore layer: " + block + " " + min + ".." + max);
            }
        }

        int sampleSize(RandomSource random, int y) {
            if (this.distribution == Distribution.HILLS) {
                return this.size;
            }
            float scale = 1;
            while (random.nextBoolean()) {
                scale *= 0.7F + random.nextFloat() * 0.6F;
            }
            scale = Math.min(scale, 4);
            if (this.depthBonus && this.max - this.min > 16) {
                scale *= 1.5F - (float) (y - this.min) / (this.max - this.min);
            }
            float target = this.size * scale;
            if (target <= 3 && random.nextBoolean()) {
                if (random.nextBoolean()) {
                    return 0;
                }
                target *= 2;
            }
            int count = Math.min(32, (int) target);
            // 零散小矿脉按期望值合并成三块一组。
            return count >= 3 ? count : random.nextInt(3) < count ? 3 : 0;
        }
    }

    public record Config(List<Layer> layers, int chance, boolean extraInfested) implements FeatureConfiguration {
        static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Layer.CODEC.listOf().fieldOf("layers").forGetter(Config::layers),
                Codec.intRange(1, 1024).fieldOf("one_in").forGetter(Config::chance),
                Codec.BOOL.fieldOf("extra_infested").forGetter(Config::extraInfested)
        ).apply(instance, Config::new));
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        if (!(context.chunkGenerator() instanceof ClassicChunkGenerator generator)) {
            return false;
        }
        WorldGenLevel world = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        ClassicBiome biome = generator.biomeAt(origin.getX() + 16, origin.getZ() + 16);
        for (Layer layer : context.config().layers) {
            // 禁用层不消耗随机数。峭壁分支还会用 rolls 作为 nextInt 的上界，必须先跳过零值。
            if (layer.rolls == 0) {
                continue;
            }
            boolean hills = layer.distribution == Distribution.HILLS;
            if (hills && biome != ClassicBiome.HILLS && biome != ClassicBiome.EDGE) {
                continue;
            }
            // 峭壁绿宝石为独立的 3～8 次单块尝试，其余矿种每轮先过 1/10 判定。
            int rolls = hills ? 3 + random.nextInt(layer.rolls) : layer.rolls;
            for (int i = 0; i < rolls; i++) {
                if (!hills && random.nextInt(context.config().chance) != 0) {
                    continue;
                }
                int x = origin.getX() + random.nextInt(16);
                int y = layer.min + (int) (layer.distribution.sample(random) * (layer.max - layer.min + 1));
                int z = origin.getZ() + random.nextInt(16);
                BlockPos pos = new BlockPos(x, y, z);
                if (world.getBlockState(pos).is(Blocks.STONE)) {
                    grow(world, generator, random, pos, layer.block, layer.sampleSize(random, y));
                }
            }
        }
        if (context.config().extraInfested) {
            extraInfested(world, generator, random, origin);
        }
        return true;
    }

    private static void extraInfested(WorldGenLevel world, ClassicChunkGenerator generator, RandomSource random, BlockPos origin) {
        int total = 0;
        int highest = 64;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int y = world.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX() + x, origin.getZ() + z);
                highest = Math.max(highest, y);
                total += y;
            }
        }
        int size = Mth.clamp((total / 256 - 32) / 8, 2, 32);
        for (int i = 1; i < size; i++) {
            grow(world, generator, random, origin.offset(random.nextInt(16), random.nextInt(highest), random.nextInt(16)),
                    Blocks.INFESTED_STONE, size);
        }
    }

    // 每步沿一个方块面生长，只替换普通石头。最多 32 层递归，禁止越过当前装饰区域。
    private static int grow(WorldGenLevel world, ClassicChunkGenerator generator, RandomSource random, BlockPos pos, Block block, int remaining) {
        if (remaining <= 0 || !world.ensureCanWrite(pos) || !world.getBlockState(pos).is(Blocks.STONE)) {
            return 0;
        }
        Block material = block;
        if (block == Blocks.DIRT && world.getHeight(Heightmap.Types.WORLD_SURFACE_WG, pos.getX(), pos.getZ()) <= pos.getY() + 1) {
            material = generator.biomeAt(pos.getX(), pos.getZ()).sandy() ? Blocks.SAND : Blocks.GRASS_BLOCK;
        }
        if (!world.setBlock(pos, material.defaultBlockState(), Block.UPDATE_CLIENTS)) {
            return 0;
        }
        int placed = 1;
        for (int attempt = 0; attempt < 16 && placed < remaining; attempt++) {
            BlockPos next = pos.relative(net.minecraft.core.Direction.from3DDataValue(random.nextInt(6)));
            placed += grow(world, generator, random, next, block, remaining - placed);
        }
        return placed;
    }
}
