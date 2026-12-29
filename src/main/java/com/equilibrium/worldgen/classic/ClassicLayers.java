package com.equilibrium.worldgen.classic;

import java.util.concurrent.atomic.AtomicReferenceArray;
import static com.equilibrium.worldgen.classic.ClassicBiome.*;

// Adapted from Moderner Beta 4.1.10, configuredLayers11Era and fractal layers (MIT).
final class ClassicLayers {
    private static final ClassicBiome[] LAND = {DESERT, FOREST, HILLS, SWAMP, PLAINS, TAIGA, JUNGLE};
    private final long worldSeed;
    private final Layer result;
    private final long voronoiSeed;

    ClassicLayers(long seed, boolean largeBiomes) {
        this.worldSeed = seed;
        this.voronoiSeed = this.layerSeed(10);
        Layer land = this.layer(1, (x, z, random) -> (x == 0 && z == 0) || random.next(10) == 0 ? PLAINS : OCEAN);
        land = this.island(this.zoom(land, 2000, true), 1);
        land = this.island(this.zoom(land, 2001, false), 2);
        // 后续各层会替换 land。闭包捕获的是这一阶段的结果，盐值和叠加次序共同决定同种子的群系边界。
        Layer climate = land;
        land = this.layer(2, (x, z, random) -> climate.at(x, z) == PLAINS && random.next(5) == 0 ? ICE : climate.at(x, z));
        land = this.island(this.zoom(land, 2002, false), 3);
        land = this.island(this.zoom(land, 2003, false), 4);
        // R196 跳过蘑菇岛生成，河流和陆地从这里分支。
        // 1.6.4 的巨型群系多做两次二倍缩放。河流分支还要计入山丘生成前的两层，才能与陆地对齐。
        int biomeZooms = largeBiomes ? 6 : 4;
        Layer rivers = this.rivers(land, biomeZooms + 2);
        Layer islands = land;
        land = this.layer(200, (x, z, random) -> {
            ClassicBiome base = islands.at(x, z);
            ClassicBiome selected = LAND[random.next(LAND.length)];
            return switch (base) {
                case PLAINS -> selected;
                case ICE, FROZEN_OCEAN -> selected == TAIGA ? TAIGA : ICE;
                default -> base;
            };
        });
        Layer regions = this.zoom(this.zoom(land, 1000, false), 1001, false);
        land = this.layer(1000, (x, z, random) -> {
            ClassicBiome biome = regions.at(x, z);
            return regions.interior(x, z, biome) && random.next(3) == 0 ? biome.hills() : biome;
        });
        land = this.island(this.zoom(land, 1000, false), 3);
        Layer coast = this.zoom(land, 1001, false);
        land = this.layer(1000, (x, z, random) -> {
            ClassicBiome biome = coast.at(x, z);
            if (biome == HILLS) {
                return coast.interior(x, z, biome) ? HILLS : EDGE;
            }
            if (biome != OCEAN && biome != SWAMP && coast.touchesOcean(x, z)) {
                return BEACH;
            }
            if ((biome == SWAMP && random.next(6) == 0)
                    || ((biome == JUNGLE || biome == JUNGLE_HILLS) && random.next(8) == 0)) {
                return biome == SWAMP ? SWAMP_RIVER : JUNGLE_RIVER;
            }
            return biome;
        });
        // 前两层（1000、1001）已处理岛屿和海岸。保留旧盐值，普通尺寸的存档仍按原序列生成。
        for (int i = 2; i < biomeZooms; i++) {
            land = this.zoom(land, 1000 + i, false);
        }
        Layer biomes = this.smooth(land);
        this.result = this.layer(0, (x, z, random) -> {
            ClassicBiome biome = biomes.at(x, z);
            if (biome == OCEAN || rivers.at(x, z) != RIVER) {
                return biome;
            }
            return switch (biome) {
                case ICE -> FROZEN_RIVER;
                case DESERT, DESERT_HILLS -> DESERT_RIVER;
                case JUNGLE, JUNGLE_HILLS -> JUNGLE_RIVER;
                case SWAMP -> SWAMP_RIVER;
                default -> RIVER;
            };
        });
    }

    ClassicBiome biome(int x, int z) {
        return this.result.at(x, z);
    }

    // R196 在四格群系网格上计算高度，用二维 Voronoi 选择地表和洞穴使用的群系。
    ClassicBiome atBlock(int x, int z) {
        int qx = (x - 2) >> 2;
        int qz = (z - 2) >> 2;
        double nearest = Double.MAX_VALUE;
        int selected = 0;
        for (int corner = 0; corner < 4; corner++) {
            int px = (qx + (corner & 1)) << 2;
            int pz = (qz + (corner >> 1)) << 2;
            LocalRandom random = new LocalRandom(this.voronoiSeed, px, pz);
            double dx = x - 2 - px - (random.next(1024) / 1024.0 - 0.5) * 3.6;
            double dz = z - 2 - pz - (random.next(1024) / 1024.0 - 0.5) * 3.6;
            double distance = dx * dx + dz * dz;
            if (distance < nearest) {
                nearest = distance;
                selected = corner;
            } else if (distance == nearest) {
                selected = 3;
            }
        }
        return this.biome(qx + (selected & 1), qz + (selected >> 1));
    }

    private Layer rivers(Layer land, int zooms) {
        // 河流分支借用两个不同的群系值标记分区，只在边界生成河道。
        Layer river = this.layer(100, (x, z, random) -> land.at(x, z) == OCEAN ? OCEAN
                : random.next(2) == 0 ? FOREST : PLAINS);
        for (int i = 0; i < zooms; i++) {
            river = this.zoom(river, 1000 + i, false);
        }
        Layer regions = river;
        return this.smooth(this.layer(0, (x, z, random) -> {
            ClassicBiome here = regions.at(x, z);
            return here == OCEAN || !regions.interior(x, z, here) ? RIVER : PLAINS;
        }));
    }

    private Layer island(Layer parent, int salt) {
        return this.layer(salt, (x, z, random) -> {
            ClassicBiome center = parent.at(x, z);
            ClassicBiome selected = center;
            if (center == OCEAN) {
                int count = 0;
                for (int dz = -1; dz <= 1; dz += 2) {
                    for (int dx = -1; dx <= 1; dx += 2) {
                        ClassicBiome neighbor = parent.at(x + dx, z + dz);
                        if (neighbor != OCEAN && random.next(++count) == 0) {
                            selected = neighbor;
                        }
                    }
                }
                if (count == 0 || random.next(3) == 0) {
                    return selected;
                }
            } else if (!parent.diagonalTouchesOcean(x, z) || random.next(5) != 0) {
                return center;
            }
            return selected == ICE ? FROZEN_OCEAN : OCEAN;
        });
    }

    private Layer smooth(Layer parent) {
        return this.layer(1000, (x, z, random) -> {
            ClassicBiome west = parent.at(x - 1, z);
            ClassicBiome north = parent.at(x, z - 1);
            boolean horizontal = west == parent.at(x + 1, z);
            boolean vertical = north == parent.at(x, z + 1);
            if (horizontal && vertical) {
                return random.next(2) == 0 ? west : north;
            }
            return horizontal ? west : vertical ? north : parent.at(x, z);
        });
    }

    private Layer zoom(Layer parent, int salt, boolean fuzzy) {
        return this.layer(salt, (x, z, random) -> {
            int px = x >> 1;
            int pz = z >> 1;
            ClassicBiome a = parent.at(px, pz);
            if ((x & 1) == 0 && (z & 1) == 0) {
                return a;
            }
            random.start(px << 1, pz << 1);
            int south = random.next(2);
            if ((x & 1) == 0) {
                return south == 0 ? a : parent.at(px, pz + 1);
            }
            int east = random.next(2);
            if ((z & 1) == 0) {
                return east == 0 ? a : parent.at(px + 1, pz);
            }
            ClassicBiome b = parent.at(px + 1, pz);
            ClassicBiome c = parent.at(px, pz + 1);
            ClassicBiome d = parent.at(px + 1, pz + 1);
            if (!fuzzy) {
                if (b == c && c == d) {
                    return b;
                }
                if (a == b && (a == c || a == d || c != d) || a == c && (a == d || b != d) || a == d && b != c) {
                    return a;
                }
                if (b == c && a != d || b == d && a != c) {
                    return b;
                }
                if (c == d && a != b) {
                    return c;
                }
            }
            return switch (random.next(4)) {
                case 0 -> a;
                case 1 -> b;
                case 2 -> c;
                default -> d;
            };
        });
    }

    private Layer layer(long salt, Sampler sampler) {
        return new Layer(this.layerSeed(salt), sampler);
    }

    private long layerSeed(long salt) {
        long base = salt;
        long seed = this.worldSeed;
        for (int i = 0; i < 3; i++) {
            base = mix(base, salt);
        }
        for (int i = 0; i < 3; i++) {
            seed = mix(seed, base);
        }
        return seed;
    }

    private static long mix(long seed, long value) {
        return seed * (seed * 6364136223846793005L + 1442695040888963407L) + value;
    }

    private static final class LocalRandom {
        private final long base;
        private long state;

        LocalRandom(long base, int x, int z) {
            this.base = base;
            this.start(x, z);
        }

        void start(int x, int z) {
            this.state = mix(mix(mix(mix(this.base, x), z), x), z);
        }

        int next(int bound) {
            int value = (int) Math.floorMod(this.state >> 24, (long) bound);
            this.state = mix(this.state, this.base);
            return value;
        }
    }

    private interface Sampler {
        ClassicBiome sample(int x, int z, LocalRandom random);
    }

    private record Cell(int x, int z, ClassicBiome biome) {
    }

    private static final class Layer {
        private final long seed;
        private final Sampler sampler;
        // 只缓存不可变的采样结果，随机状态由每个坐标独立持有。
        private final AtomicReferenceArray<Cell> cache = new AtomicReferenceArray<>(4096);

        Layer(long seed, Sampler sampler) {
            this.seed = seed;
            this.sampler = sampler;
        }

        ClassicBiome at(int x, int z) {
            int slot = (x & 63) | ((z & 63) << 6);
            Cell cell = this.cache.get(slot);
            if (cell != null && cell.x == x && cell.z == z) {
                return cell.biome;
            }
            ClassicBiome value = this.sampler.sample(x, z, new LocalRandom(this.seed, x, z));
            this.cache.set(slot, new Cell(x, z, value));
            return value;
        }

        boolean interior(int x, int z, ClassicBiome center) {
            return this.at(x - 1, z) == center && this.at(x + 1, z) == center && this.at(x, z - 1) == center && this.at(x, z + 1) == center;
        }

        boolean touchesOcean(int x, int z) {
            return this.at(x - 1, z) == OCEAN || this.at(x + 1, z) == OCEAN || this.at(x, z - 1) == OCEAN || this.at(x, z + 1) == OCEAN;
        }

        boolean diagonalTouchesOcean(int x, int z) {
            return this.at(x - 1, z - 1) == OCEAN || this.at(x + 1, z - 1) == OCEAN
                    || this.at(x - 1, z + 1) == OCEAN || this.at(x + 1, z + 1) == OCEAN;
        }
    }
}
