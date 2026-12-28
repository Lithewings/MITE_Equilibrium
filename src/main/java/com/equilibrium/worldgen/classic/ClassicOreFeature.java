package com.equilibrium.worldgen.classic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.FeatureConfig;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.List;

// 一个配置条目对应一类矿层，使用 1.21.1 的 Feature 接口和区块随机数。
public final class ClassicOreFeature extends Feature<ClassicOreFeature.Config> {
    public ClassicOreFeature() {
        super(Config.CODEC);
    }

    public enum Distribution implements StringIdentifiable {
        HIGH, LOW, COPPER, CENTER, HILLS;

        @Override
        public String asString() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }

        float sample(Random random) {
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
                Registries.BLOCK.getCodec().fieldOf("block").forGetter(Layer::block),
                Codec.intRange(0, 255).fieldOf("min_y").forGetter(Layer::min),
                Codec.intRange(0, 255).fieldOf("max_y").forGetter(Layer::max),
                Codec.intRange(0, 4096).fieldOf("rolls").forGetter(Layer::rolls),
                Codec.intRange(1, 32).fieldOf("size").forGetter(Layer::size),
                StringIdentifiable.createCodec(Distribution::values).fieldOf("distribution").forGetter(Layer::distribution),
                Codec.BOOL.optionalFieldOf("depth_bonus", false).forGetter(Layer::depthBonus)
        ).apply(instance, Layer::new));

        public Layer {
            if (min > max || block == Blocks.STONE) {
                throw new IllegalArgumentException("Invalid classic ore layer: " + block + " " + min + ".." + max);
            }
        }

        int sampleSize(Random random, int y) {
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

    public record Config(List<Layer> layers, int chance, boolean extraInfested) implements FeatureConfig {
        static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Layer.CODEC.listOf().fieldOf("layers").forGetter(Config::layers),
                Codec.intRange(1, 1024).fieldOf("one_in").forGetter(Config::chance),
                Codec.BOOL.fieldOf("extra_infested").forGetter(Config::extraInfested)
        ).apply(instance, Config::new));
    }

    @Override
    public boolean generate(FeatureContext<Config> context) {
        if (!(context.getGenerator() instanceof ClassicChunkGenerator generator)) {
            return false;
        }
        StructureWorldAccess world = context.getWorld();
        Random random = context.getRandom();
        BlockPos origin = context.getOrigin();
        ClassicBiome biome = generator.biomeAt(origin.getX() + 16, origin.getZ() + 16);
        for (Layer layer : context.getConfig().layers) {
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
                if (!hills && random.nextInt(context.getConfig().chance) != 0) {
                    continue;
                }
                int x = origin.getX() + random.nextInt(16);
                int y = layer.min + (int) (layer.distribution.sample(random) * (layer.max - layer.min + 1));
                int z = origin.getZ() + random.nextInt(16);
                BlockPos pos = new BlockPos(x, y, z);
                if (world.getBlockState(pos).isOf(Blocks.STONE)) {
                    grow(world, generator, random, pos, layer.block, layer.sampleSize(random, y));
                }
            }
        }
        if (context.getConfig().extraInfested) {
            extraInfested(world, generator, random, origin);
        }
        return true;
    }

    private static void extraInfested(StructureWorldAccess world, ClassicChunkGenerator generator, Random random, BlockPos origin) {
        int total = 0;
        int highest = 64;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int y = world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, origin.getX() + x, origin.getZ() + z);
                highest = Math.max(highest, y);
                total += y;
            }
        }
        int size = MathHelper.clamp((total / 256 - 32) / 8, 2, 32);
        for (int i = 1; i < size; i++) {
            grow(world, generator, random, origin.add(random.nextInt(16), random.nextInt(highest), random.nextInt(16)),
                    Blocks.INFESTED_STONE, size);
        }
    }

    // 每步沿一个方块面生长，只替换普通石头。最多 32 层递归，禁止越过当前装饰区域。
    private static int grow(StructureWorldAccess world, ClassicChunkGenerator generator, Random random, BlockPos pos, Block block, int remaining) {
        if (remaining <= 0 || !world.isValidForSetBlock(pos) || !world.getBlockState(pos).isOf(Blocks.STONE)) {
            return 0;
        }
        Block material = block;
        if (block == Blocks.DIRT && world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, pos.getX(), pos.getZ()) <= pos.getY() + 1) {
            material = generator.biomeAt(pos.getX(), pos.getZ()).sandy() ? Blocks.SAND : Blocks.GRASS_BLOCK;
        }
        if (!world.setBlockState(pos, material.getDefaultState(), Block.NOTIFY_LISTENERS)) {
            return 0;
        }
        int placed = 1;
        for (int attempt = 0; attempt < 16 && placed < remaining; attempt++) {
            BlockPos next = pos.offset(net.minecraft.util.math.Direction.byId(random.nextInt(6)));
            placed += grow(world, generator, random, next, block, remaining - placed);
        }
        return placed;
    }
}
