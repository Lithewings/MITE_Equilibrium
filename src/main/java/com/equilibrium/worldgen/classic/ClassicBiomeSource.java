package com.equilibrium.worldgen.classic;

import com.mojang.serialization.Codec;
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
            RegistryOps.<Biome, ClassicBiomeSource>retrieveGetter(Registries.BIOME),
            // 新世界由预设显式开启。旧存档的 biome_source 为空，解码时必须沿用普通尺寸。
            Codec.BOOL.optionalFieldOf("large_biomes", false).forGetter(ClassicBiomeSource::largeBiomes)
    ).apply(instance, ClassicBiomeSource::new));

    private final EnumMap<ClassicBiome, Holder<Biome>> biomes = new EnumMap<>(ClassicBiome.class);
    private final boolean largeBiomes;
    // 预览工具可能在服务端绑定真实种子前查询群系。
    private volatile ClassicLayers layers;

    private ClassicBiomeSource(HolderGetter<Biome> lookup, boolean largeBiomes) {
        this.largeBiomes = largeBiomes;
        this.layers = new ClassicLayers(0L, largeBiomes);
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

    boolean largeBiomes() {
        return this.largeBiomes;
    }

    void bind(ClassicLayers layers) {
        this.layers = layers;
    }
}
