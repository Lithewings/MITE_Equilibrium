package com.equilibrium.worldgen.classic;

// Adapted from Moderner Beta 4.1.10 (MIT), see LICENSE-Moderner-Beta.txt.

import net.minecraft.util.math.MathHelper;

import java.util.Random;

/*
 * Used for additional info: https://adrianb.io/2014/08/09/perlinnoise.html
 */
final class PerlinNoise {
    private final int[] permutations = new int[512];
    private final double offsetX;
    private final double offsetY;
    private final double offsetZ;

    PerlinNoise(Random random) {
        this.offsetX = random.nextDouble() * 256.0;
        this.offsetY = random.nextDouble() * 256.0;
        this.offsetZ = random.nextDouble() * 256.0;

        for (int i = 0; i < 256; i++) {
            this.permutations[i] = i;
        }

        for (int i = 0; i < 256; i++) {
            int j = random.nextInt(256 - i) + i;
            int k = this.permutations[i];

            this.permutations[i] = this.permutations[j];
            this.permutations[j] = k;

            this.permutations[i + 256] = this.permutations[i];
        }
    }

    double sampleXZ(double x, double z, double frequency) {
        frequency = 1.0D / frequency;

        x = x + this.offsetX;
        z = z + this.offsetZ;

        int floorX = MathHelper.floor(x);
        int floorZ = MathHelper.floor(z);

        int X = floorX & 0xFF;
        int Z = floorZ & 0xFF;

        x -= floorX;
        z -= floorZ;

        double u = fade(x);
        double w = fade(z);

        int A = this.permutations[X];
        int AA = this.permutations[A] + Z;
        int B = this.permutations[X + 1];
        int BA = this.permutations[B] + Z;

        double lerp0 = lerp(
            u,
            grad(this.permutations[AA], x, 0.0D, z),
            grad(this.permutations[BA], x - 1.0D, 0.0D, z));
        double lerp1 = lerp(
            u,
            grad(this.permutations[AA + 1], x, 0.0D, z - 1.0D),
            grad(this.permutations[BA + 1], x - 1.0D, 0.0D, z - 1.0D));

        double res = lerp(w, lerp0, lerp1);

        return res * frequency;
    }

    /*
     * From vanilla PerlinNoiseSampler.
     */
    public double sampleXYZ(double x, double y, double z, double yScale, double yMax) {
        x += this.offsetX;
        y += this.offsetY;
        z += this.offsetZ;

        int floorX = MathHelper.floor(x);
        int floorY = MathHelper.floor(y);
        int floorZ = MathHelper.floor(z);

        x -= floorX;
        y -= floorY;
        z -= floorZ;

        double yOffset = 0.0;
        if (yScale != 0.0) {
            if (yMax >= 0.0 && yMax < y) {
                yOffset = yMax;
            } else {
                yOffset = y;
            }

            yOffset = MathHelper.floor(yOffset / yScale + 1.0000000116860974E-7) * yScale;
        }

        return this.sampleXYZ(floorX, floorY, floorZ, x, y - yOffset, z, y);
    }

    /*
     * From vanilla PerlinNoiseSampler.
     */
    private double sampleXYZ(int floorX, int floorY, int floorZ, double localX, double localOffsetY, double localZ, double localY) {
        int X = floorX & 0xFF;
        int Y = floorY & 0xFF;
        int Z = floorZ & 0xFF;

        int A =  this.permutations[X] + Y;
        int AA = this.permutations[A] + Z;
        int AB = this.permutations[A + 1] + Z;
        int B =  this.permutations[X + 1] + Y;
        int BA = this.permutations[B] + Z;
        int BB = this.permutations[B + 1] + Z;

        // Calculate dot of hashed gradient vector against 8 location vectors.
        double grad0 = grad(this.permutations[AA], localX, localOffsetY, localZ);
        double grad1 = grad(this.permutations[BA], localX - 1.0, localOffsetY, localZ);

        double grad2 = grad(this.permutations[AB], localX, localOffsetY - 1.0, localZ);
        double grad3 = grad(this.permutations[BB], localX - 1.0, localOffsetY - 1.0, localZ);

        double grad4 = grad(this.permutations[AA + 1], localX, localOffsetY, localZ - 1.0);
        double grad5 = grad(this.permutations[BA + 1], localX - 1.0, localOffsetY, localZ - 1.0);

        double grad6 = grad(this.permutations[AB + 1], localX, localOffsetY - 1.0, localZ - 1.0);
        double grad7 = grad(this.permutations[BB + 1], localX - 1.0, localOffsetY - 1.0, localZ - 1.0);

        double u = fade(localX);
        double v = fade(localY);
        double w = fade(localZ);

        return MathHelper.lerp3(u, v, w, grad0, grad1, grad2, grad3, grad4, grad5, grad6, grad7);
    }

    private static double lerp(double delta, double start, double end) {
        return start + delta * (end - start);
    }

    // Using alternate function from
    // https://adrianb.io/2014/08/09/perlinnoise.html
    private static double grad(int hash, double x, double y, double z) {
        switch (hash & 0xF) {
            case 0x0:
                return x + y;
            case 0x1:
                return -x + y;
            case 0x2:
                return x - y;
            case 0x3:
                return -x - y;
            case 0x4:
                return x + z;
            case 0x5:
                return -x + z;
            case 0x6:
                return x - z;
            case 0x7:
                return -x - z;
            case 0x8:
                return y + z;
            case 0x9:
                return -y + z;
            case 0xA:
                return y - z;
            case 0xB:
                return -y - z;
            case 0xC:
                return y + x;
            case 0xD:
                return -y + z;
            case 0xE:
                return y - x;
            case 0xF:
                return -y - z;
            default:
                return 0; // never happens
        }
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }
}
