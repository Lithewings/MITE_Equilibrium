package com.equilibrium.worldgen.classic;

// 采样器与缓存只属于一个世界，不跨种子共享。
record ClassicWorld(long seed, ClassicLayers layers, ClassicTerrain terrain, ClassicCaves caves) {
    ClassicWorld(long seed, boolean largeBiomes) {
        this(seed, new ClassicLayers(seed, largeBiomes));
    }

    private ClassicWorld(long seed, ClassicLayers layers) {
        this(seed, layers, new ClassicTerrain(seed, layers), new ClassicCaves(seed, layers));
    }
}
