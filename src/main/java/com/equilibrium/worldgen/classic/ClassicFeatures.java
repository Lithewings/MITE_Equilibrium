package com.equilibrium.worldgen.classic;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

// 只过滤本生成器使用的列表。共享群系注册项、其他模组的装饰及默认世界不变。
final class ClassicFeatures implements Function<Holder<Biome>, BiomeGenerationSettings> {
    // fossil_lower 的高度上限为 -8，复古世界的底部为 0，不能沿用。
    private static final Set<String> REPLACED = Set.of("fossil_lower", "amethyst_geode", "underwater_magma", "monster_room_deep",
            "lake_lava_underground", "lake_lava_surface", "spring_water", "spring_lava", "spring_lava_frozen");
    private static final Set<String> MOD_ORES = Set.of("ore_custom_overworld", "silver_ore_overworld", "gravel", "gravel_upper");
    private final Map<BiomeGenerationSettings, BiomeGenerationSettings> cache = new ConcurrentHashMap<>();

    @Override
    public BiomeGenerationSettings apply(Holder<Biome> entry) {
        return this.cache.computeIfAbsent(entry.value().getGenerationSettings(), ClassicFeatures::filter);
    }

    private static BiomeGenerationSettings filter(BiomeGenerationSettings original) {
        BiomeGenerationSettings.PlainBuilder builder = new BiomeGenerationSettings.PlainBuilder();
        for (int step = 0; step < original.features().size(); step++) {
            for (Holder<PlacedFeature> feature : original.features().get(step)) {
                if (!feature.unwrapKey().map(key -> replaced(key.location())).orElse(false)) {
                    builder.addFeature(step, feature);
                }
            }
        }
        return builder.build();
    }

    private static boolean replaced(ResourceLocation id) {
        return switch (id.getNamespace()) {
            // 只检查原版命名空间的 ore_ 前缀。其他模组的同前缀特征仍参与装饰。
            case "minecraft" -> id.getPath().startsWith("ore_") || REPLACED.contains(id.getPath());
            case "miteequilibrium" -> MOD_ORES.contains(id.getPath());
            default -> false;
        };
    }
}
