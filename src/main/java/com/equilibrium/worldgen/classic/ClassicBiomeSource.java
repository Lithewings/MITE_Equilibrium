package com.equilibrium.worldgen.classic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

import java.util.EnumMap;
import java.util.stream.Stream;

public final class ClassicBiomeSource extends BiomeSource {
    public static final Identifier ID = Identifier.of("miteequilibrium", "classic_164");
    public static final MapCodec<ClassicBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryOps.<Biome, ClassicBiomeSource>getEntryLookupCodec(RegistryKeys.BIOME),
            // 新世界由预设显式开启。旧存档的 biome_source 为空，解码时必须沿用普通尺寸。
            Codec.BOOL.optionalFieldOf("large_biomes", false).forGetter(ClassicBiomeSource::largeBiomes)
    ).apply(instance, ClassicBiomeSource::new));

    private final EnumMap<ClassicBiome, RegistryEntry<Biome>> biomes = new EnumMap<>(ClassicBiome.class);
    private final boolean largeBiomes;
    // 预览工具可能在服务端绑定真实种子前查询群系。
    private volatile ClassicLayers layers;

    private ClassicBiomeSource(RegistryEntryLookup<Biome> lookup, boolean largeBiomes) {
        this.largeBiomes = largeBiomes;
        this.layers = new ClassicLayers(0L, largeBiomes);
        for (ClassicBiome biome : ClassicBiome.values()) {
            this.biomes.put(biome, lookup.getOrThrow(biome.key));
        }
    }

    @Override
    protected MapCodec<? extends BiomeSource> getCodec() {
        return CODEC;
    }

    @Override
    protected Stream<RegistryEntry<Biome>> biomeStream() {
        return this.biomes.values().stream().distinct();
    }

    @Override
    public RegistryEntry<Biome> getBiome(int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler noise) {
        return this.biomes.get(this.layers.biome(x, z));
    }

    boolean largeBiomes() {
        return this.largeBiomes;
    }

    void bind(ClassicLayers layers) {
        this.layers = layers;
    }
}
