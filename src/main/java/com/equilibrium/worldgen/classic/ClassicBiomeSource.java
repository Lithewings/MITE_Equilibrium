package com.equilibrium.worldgen.classic;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.EnumMap;
import java.util.stream.Stream;

public final class ClassicBiomeSource extends BiomeSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("miteequilibrium", "classic_164");
    public static final MapCodec<ClassicBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryOps.<Biome, ClassicBiomeSource>retrieveGetter(Registries.BIOME)
    ).apply(instance, ClassicBiomeSource::new));

    private final EnumMap<ClassicBiome, Holder<Biome>> biomes = new EnumMap<>(ClassicBiome.class);
    // 预览工具可能在服务端绑定真实种子前查询群系。
    private volatile ClassicLayers layers = new ClassicLayers(0L);

    private ClassicBiomeSource(HolderGetter<Biome> lookup) {
        for (ClassicBiome biome : ClassicBiome.values()) {
            this.biomes.put(biome, lookup.getOrThrow(biome.key));
        }
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return this.biomes.values().stream().distinct();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler noise) {
        return this.biomes.get(this.layers.biome(x, z));
    }

    void bind(ClassicLayers layers) {
        this.layers = layers;
    }
}
