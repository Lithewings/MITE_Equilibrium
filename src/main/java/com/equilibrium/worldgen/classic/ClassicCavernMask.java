package com.equilibrium.worldgen.classic;

import java.util.Random;

// 64×48×64 的洞网先向外扩展，再用 3×3×3 邻域的多数值平滑内壁。
final class ClassicCavernMask {
    private static final int WIDTH = 64;
    private static final int HEIGHT = 48;
    private static final int SLICE = WIDTH * WIDTH;
    private static final int[] STEPS = {-SLICE, SLICE, -1, 1, -WIDTH, WIDTH};
    private final byte[] air = new byte[HEIGHT * SLICE];
    private final int bottom;

    ClassicCavernMask(ClassicCaveNetwork.Site site) {
        Random random = new Random(site.seed());
        // 固定洞网与普通洞网进入形状计算前消耗的随机数不同，合并分支会改变整个洞网。
        if (site.legacy()) {
            random.nextInt(200);
            random.nextInt(2);
            random.nextLong();
        } else {
            random.nextInt();
        }
        int mode = random.nextInt(3);
        int shellPasses = mode == 0 ? 2 : mode == 1 ? random.nextInt(3) : 0;
        int passes = random.nextInt(57) + 8;
        int before = mode == 0 ? passes : mode == 1 ? random.nextInt(passes + 1) : 0;
        if (passes - before + shellPasses < 2) {
            before -= 2;
        }
        byte[] shell = new byte[this.air.length];
        byte[] workspace = new byte[this.air.length];
        expand(shell, workspace, random, site.mycelium() || random.nextBoolean());
        smooth(shell, workspace, shellPasses);
        this.interior(site, random);
        smooth(this.air, workspace, before);
        for (int i = 0; i < this.air.length; i++) {
            this.air[i] &= shell[i];
        }
        smooth(this.air, workspace, passes - before);
        this.sealEdges();
        int first = 0;
        while (first < this.air.length && this.air[first] == 0) {
            first++;
        }
        this.bottom = first / SLICE;
    }

    int bottom() {
        return this.bottom;
    }

    boolean open(int x, int y, int z) {
        return this.air[x + z * WIDTH + y * SLICE] != 0;
    }

    private static void expand(byte[] shell, byte[] snapshot, Random random, boolean raised) {
        for (int x = 16; x < 48; x++) {
            for (int z = 16; z < 48; z++) {
                double dx = x - 31.5;
                double dz = z - 31.5;
                if (dx * dx + dz * dz <= 256) {
                    for (int y = raised ? 24 : 16; y < 32; y++) {
                        shell[x + z * WIDTH + y * SLICE] = 1;
                    }
                }
            }
        }
        // 轮内新开的格子在下一轮才参与扩展。
        for (int pass = 0; pass < 32; pass++) {
            System.arraycopy(shell, 0, snapshot, 0, shell.length);
            for (int x = 1; x < WIDTH - 1; x++) {
                for (int z = 1; z < WIDTH - 1; z++) {
                    for (int i = x + z * WIDTH + SLICE; i < shell.length - SLICE; i += SLICE) {
                        if (snapshot[i] != 0) {
                            shell[i + STEPS[random.nextInt(6)]] = 1;
                        }
                    }
                }
            }
        }
    }

    private void interior(ClassicCaveNetwork.Site site, Random random) {
        for (int i = 0; i < this.air.length; i++) {
            this.air[i] = (byte) (random.nextFloat() < 0.5F ? 1 : 0);
        }
        if (!site.legacy()) {
            this.corner(random, 0.51F);
            this.corner(random, 0.49F);
        }
        if (site.mycelium()) {
            if (!site.legacy() && random.nextBoolean()) {
                this.thicken(random, false);
            }
        } else {
            this.corner(random, 0.48F);
            if (random.nextFloat() < 0.8F) {
                this.thicken(random, random.nextBoolean());
                return;
            }
            if (!random.nextBoolean()) {
                return;
            }
        }
        this.fill(random, 0, 0, 0, WIDTH, HEIGHT / 2, WIDTH, 0.51F + 0.01F * random.nextFloat());
    }

    private void thicken(Random random, boolean floor) {
        int amount = random.nextInt(HEIGHT / 2 + 1);
        this.fill(random, 0, floor ? 0 : HEIGHT - amount, 0, WIDTH, amount, WIDTH, 0.47F);
    }

    private void corner(Random random, float chance) {
        if (!random.nextBoolean()) {
            return;
        }
        int w;
        int h;
        int d;
        do {
            w = 1 + random.nextInt(WIDTH);
            h = 1 + random.nextInt(HEIGHT);
            d = 1 + random.nextInt(WIDTH);
        } while (w * h * d > this.air.length / 2);
        this.fill(random, random.nextBoolean() ? 0 : WIDTH - w, random.nextBoolean() ? 0 : HEIGHT - h,
                random.nextBoolean() ? 0 : WIDTH - d, w, h, d, chance);
    }

    private void fill(Random random, int x0, int y0, int z0, int w, int h, int d, float chance) {
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                for (int y = y0; y < y0 + h; y++) {
                    this.air[x + z * WIDTH + y * SLICE] = (byte) (random.nextFloat() < chance ? 1 : 0);
                }
            }
        }
    }

    // 把 27 格求和拆成三个方向的三格滑动和，每个中间值都能装进一个 byte。
    private static void smooth(byte[] data, byte[] temp, int passes) {
        byte[] rows = new byte[data.length];
        for (int pass = 0; pass < passes; pass++) {
            for (int i = 1; i < data.length - 1; i++) {
                rows[i] = (byte) (data[i - 1] + data[i] + data[i + 1]);
            }
            for (int i = WIDTH; i < data.length - WIDTH; i++) {
                temp[i] = (byte) (rows[i - WIDTH] + rows[i] + rows[i + WIDTH]);
            }
            for (int y = 1; y < HEIGHT - 1; y++) {
                for (int z = 1; z < WIDTH - 1; z++) {
                    int start = y * SLICE + z * WIDTH;
                    for (int i = start + 1; i < start + WIDTH - 1; i++) {
                        data[i] = (byte) (temp[i - SLICE] + temp[i] + temp[i + SLICE] >= 14 ? 1 : 0);
                    }
                }
            }
        }
    }

    private void sealEdges() {
        for (int i = 0; i < SLICE; i++) {
            this.seal(i, SLICE, HEIGHT);
        }
        for (int y = 0; y < HEIGHT; y++) {
            for (int n = 0; n < WIDTH; n++) {
                this.seal(y * SLICE + n, WIDTH, WIDTH);
                this.seal(y * SLICE + n * WIDTH, 1, WIDTH);
            }
        }
    }

    private void seal(int first, int stride, int size) {
        int last = first + stride * (size - 1);
        this.air[first] &= this.air[first + stride];
        this.air[last] &= this.air[last - stride];
    }
}
