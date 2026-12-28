package com.equilibrium.worldgen.classic;

import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.GenerationSettings;
import net.minecraft.world.gen.feature.PlacedFeature;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

// 只过滤本生成器使用的列表。共享群系注册项、其他模组的装饰及默认世界不变。
final class ClassicFeatures implements Function<RegistryEntry<Biome>, GenerationSettings> {
    // fossil_lower 的高度上限为 -8，复古世界的底部为 0，不能沿用。
    private static final Set<String> REPLACED = Set.of("fossil_lower", "amethyst_geode", "underwater_magma", "monster_room_deep",
            "lake_lava_underground", "lake_lava_surface", "spring_water", "spring_lava", "spring_lava_frozen");
    private static final Set<String> MOD_ORES = Set.of("ore_custom_overworld", "silver_ore_overworld", "gravel", "gravel_upper");
    private final Map<GenerationSettings, GenerationSettings> cache = new ConcurrentHashMap<>();

    @Override
    public GenerationSettings apply(RegistryEntry<Biome> entry) {
        return this.cache.computeIfAbsent(entry.value().getGenerationSettings(), ClassicFeatures::filter);
    }

    private static GenerationSettings filter(GenerationSettings original) {
        GenerationSettings.Builder builder = new GenerationSettings.Builder();
        for (int step = 0; step < original.getFeatures().size(); step++) {
            for (RegistryEntry<PlacedFeature> feature : original.getFeatures().get(step)) {
                if (!feature.getKey().map(key -> replaced(key.getValue())).orElse(false)) {
                    builder.addFeature(step, feature);
                }
            }
        }
        return builder.build();
    }

    private static boolean replaced(Identifier id) {
        return switch (id.getNamespace()) {
            // 只检查原版命名空间的 ore_ 前缀。其他模组的同前缀特征仍参与装饰。
            case "minecraft" -> id.getPath().startsWith("ore_") || REPLACED.contains(id.getPath());
            case "miteequilibrium" -> MOD_ORES.contains(id.getPath());
            default -> false;
        };
    }
}
