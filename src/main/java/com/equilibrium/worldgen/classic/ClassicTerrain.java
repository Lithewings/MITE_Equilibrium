package com.equilibrium.worldgen.classic;

import net.minecraft.util.math.MathHelper;

import java.util.Random;
import java.util.concurrent.atomic.AtomicReferenceArray;

// 从 Moderner Beta 的 ChunkProviderNoise3D 提取 1.6.4 路径。每格噪声对应 4×8×4 方块。
final class ClassicTerrain {
    private static final double SCALE = 684.412;
    private final ClassicLayers layers;
    private final PerlinOctaveNoise lower;
    private final PerlinOctaveNoise upper;
    private final PerlinOctaveNoise selector;
    private final PerlinOctaveNoise depth;
    final ClassicSurface surface;
    private final AtomicReferenceArray<Column> columns = new AtomicReferenceArray<>(128 * 128);

    ClassicTerrain(long seed, ClassicLayers layers) {
        this.layers = layers;
        Random random = new Random(seed);
        this.lower = new PerlinOctaveNoise(random, 16);
        this.upper = new PerlinOctaveNoise(random, 16);
        this.selector = new PerlinOctaveNoise(random, 8);
        // 固定旧版各组噪声的初始化次序，未使用的倍频组也必须消耗随机序列。
        PerlinOctaveNoise stone = new PerlinOctaveNoise(random, 4);
        new PerlinOctaveNoise(random, 10);
        this.depth = new PerlinOctaveNoise(random, 16);
        new PerlinOctaveNoise(random, 8);
        this.surface = new ClassicSurface(layers, stone, new PerlinOctaveNoise(random, 4));
    }

    private record Column(int x, int z, double[] values) {
    }

    double[] column(int x, int z) {
        int slot = (x & 127) | ((z & 127) << 7);
        Column column = this.columns.get(slot);
        if (column == null || column.x != x || column.z != z) {
            column = this.createColumn(x, z);
            this.columns.set(slot, column);
        }
        return column.values;
    }

    private Column createColumn(int x, int z) {
        ClassicBiome center = this.layers.biome(x, z);
        float scale = 0;
        float height = 0;
        float total = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                ClassicBiome neighbor = this.layers.biome(x + dx, z + dz);
                float weight = 10.0F / MathHelper.sqrt(dx * dx + dz * dz + 0.2F) / (neighbor.depth + 2.0F);
                if (neighbor.depth > center.depth) {
                    weight *= 0.5F;
                }
                scale += neighbor.scale * weight;
                height += neighbor.depth * weight;
                total += weight;
            }
        }
        scale = scale / total * 0.9F + 0.1F;
        height = (height / total * 4.0F - 1.0F) / 8.0F;
        double variation = this.depth.sampleXZ(x, z, 200.0) / 8000.0;
        if (variation < 0) {
            variation *= -0.3;
        }
        variation = variation * 3.0 - 2.0;
        variation = variation < 0 ? Math.max(variation / 2.0, -1.0) / 2.8 : Math.min(variation, 1.0) / 8.0;
        double midpoint = 8.5 + (height + variation * 0.2) * 17.0 / 4.0;

        // 128 格分成 16 段，每段高 8 格。最后一个采样点只作插值上界，不写入 Y=128。
        double[] values = new double[17];
        values[16] = -10.0;
        for (int y = 0; y < 16; y++) {
            double offset = (y - midpoint) * 12.0 / scale;
            double blend = (this.selector.sample(x, y, z, SCALE / 80, SCALE / 160) / 10 + 1) / 2;
            double low = this.lower.sample(x, y, z, SCALE, SCALE) / 512;
            double high = this.upper.sample(x, y, z, SCALE, SCALE) / 512;
            double density = MathHelper.clampedLerp(low, high, blend) - (offset < 0 ? offset * 4 : offset);
            values[y] = y > 13 ? MathHelper.lerp((y - 13) / 3.0F, density, -10.0) : density;
        }
        return new Column(x, z, values);
    }
}
