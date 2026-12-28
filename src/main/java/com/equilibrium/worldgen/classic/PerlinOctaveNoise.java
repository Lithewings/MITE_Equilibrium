package com.equilibrium.worldgen.classic;

import java.util.Random;

// Moderner Beta 4.1.10 的 Release 倍频噪声，仅保留 1.6.4 使用的两条采样路径。
final class PerlinOctaveNoise {
    private final PerlinNoise[] noises;

    PerlinOctaveNoise(Random random, int octaves) {
        this.noises = new PerlinNoise[octaves];
        for (int i = 0; i < octaves; i++) {
            this.noises[i] = new PerlinNoise(random);
        }
    }

    private static double wrap(double value) {
        long floor = (long) Math.floor(value);
        return (value - floor) + floor % 16777216L;
    }

    double sampleXZ(int x, int z, double scale) {
        double total = 0.0;
        double frequency = 1.0;
        for (PerlinNoise noise : this.noises) {
            total += noise.sampleXZ(wrap(x * scale * frequency), wrap(z * scale * frequency), frequency);
            frequency *= 0.5;
        }
        return total;
    }

    double sample(int x, int y, int z, double horizontal, double vertical) {
        double total = 0.0;
        double frequency = 1.0;
        for (PerlinNoise noise : this.noises) {
            double yScale = vertical * frequency;
            total += noise.sampleXYZ(wrap(x * horizontal * frequency), y * yScale,
                    wrap(z * horizontal * frequency), yScale, y * yScale) / frequency;
            frequency *= 0.5;
        }
        return total;
    }
}
