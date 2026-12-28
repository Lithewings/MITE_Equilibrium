package com.equilibrium.worldgen.classic;

import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

import static com.equilibrium.OnServerInitialize.MOD_ID;

// 这里只保留地形起伏和独立群系 ID。气候、颜色、刷怪和植被由 核心数据包定义。
enum ClassicBiome {
    OCEAN("ocean", -1, 0.4F),
    PLAINS("plains", 0.1F, 0.3F),
    DESERT("desert", 0.1F, 0.2F),
    HILLS("extreme_hills", 0.3F, 1.5F),
    FOREST("forest", 0.1F, 0.3F),
    TAIGA("taiga", 0.1F, 0.4F),
    SWAMP("swamp", -0.2F, 0.1F),
    RIVER("river", -0.5F, 0),
    FROZEN_OCEAN("frozen_ocean", -1, 0.5F),
    DESERT_RIVER("desert_river", -0.5F, 0),
    SWAMP_RIVER("swamp_river", -0.5F, 0),
    JUNGLE_RIVER("jungle_river", -0.5F, 0),
    FROZEN_RIVER("frozen_river", -0.5F, 0),
    ICE("ice_plains", 0.1F, 0.3F),
    ICE_HILLS("ice_mountains", 0.3F, 1.3F),
    BEACH("beach", 0, 0.1F),
    DESERT_HILLS("desert_hills", 0.3F, 0.8F),
    FOREST_HILLS("forest_hills", 0.3F, 0.7F),
    TAIGA_HILLS("taiga_hills", 0.3F, 0.8F),
    EDGE("extreme_hills_edge", 0.2F, 0.8F),
    JUNGLE("jungle", 0.2F, 0.4F),
    JUNGLE_HILLS("jungle_hills", 1.8F, 0.5F);

    final ResourceKey<Biome> key;
    final float depth;
    final float scale;

    ClassicBiome(String path, float depth, float scale) {
        this.key = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, "classic/" + path));
        this.depth = depth;
        this.scale = scale;
    }

    boolean sandy() {
        return this == BEACH || this == DESERT || this == DESERT_HILLS;
    }

    // 仅供旧版覆土阶段判断裸露水面。修改 JSON 温度会影响现代降雪，但不会改变这张名单。
    boolean freezes() {
        return this == ICE || this == ICE_HILLS || this == TAIGA || this == TAIGA_HILLS
                || this == FROZEN_RIVER || this == FROZEN_OCEAN;
    }

    ClassicBiome hills() {
        return switch (this) {
            case DESERT -> DESERT_HILLS;
            case FOREST -> FOREST_HILLS;
            case PLAINS -> FOREST;
            case TAIGA -> TAIGA_HILLS;
            case ICE -> ICE_HILLS;
            case JUNGLE -> JUNGLE_HILLS;
            default -> this;
        };
    }
}
