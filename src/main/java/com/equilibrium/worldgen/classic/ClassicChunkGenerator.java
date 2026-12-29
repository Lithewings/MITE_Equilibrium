package com.equilibrium.worldgen.classic;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.List;
import java.util.concurrent.CompletableFuture;

// 与 Moderner Beta 一样，在区块生成器内分阶段处理旧版地形，保留新版结构与群系装饰接口。
public final class ClassicChunkGenerator extends ChunkGenerator {
    public static final MapCodec<ClassicChunkGenerator> CODEC = ClassicBiomeSource.CODEC.codec()
            .fieldOf("biome_source").xmap(ClassicChunkGenerator::new, generator -> generator.source);
    // 建造上限由维度类型决定（Y=255）。旧地形只填充 Y=0～127，海平面 63 以下才填水。
    static final int SEA = 63;
    static final int TERRAIN_HEIGHT = 128;
    private final ClassicBiomeSource source;
    // 在服务端提供真实种子之前，预览工具与群系源都按种子 0 取样。
    private volatile ClassicWorld world;

    public ClassicChunkGenerator(ClassicBiomeSource source) {
        super(source, new ClassicFeatures());
        this.source = source;
        this.world = new ClassicWorld(0L, source.largeBiomes());
    }

    @Override
    protected MapCodec<ClassicChunkGenerator> getCodec() {
        return CODEC;
    }

    ClassicBiome biomeAt(int x, int z) {
        return this.world.layers().atBlock(x, z);
    }

    // 生成器反序列化时还没有世界种子。区块任务启动前，给本世界的各阶段绑定同一份采样器。
    @Override
    public StructurePlacementCalculator createStructurePlacementCalculator(RegistryWrapper<StructureSet> structures,
                                                                           NoiseConfig noise, long seed) {
        ClassicWorld seeded = new ClassicWorld(seed, this.source.largeBiomes());
        this.source.bind(seeded.layers());
        this.world = seeded;
        return super.createStructurePlacementCalculator(structures, noise, seed);
    }

    @Override
    public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig noise, StructureAccessor structures, Chunk chunk) {
        ClassicTerrain terrain = this.world.terrain();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int startX = chunk.getPos().getStartX();
        int startZ = chunk.getPos().getStartZ();
        for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
                BlockState[] column = sample(terrain, x, z);
                for (int y = 0; y < TERRAIN_HEIGHT; y++) {
                    if (!column[y].isAir()) {
                        chunk.setBlockState(pos.set(x, y, z), column[y], false);
                    }
                }
            }
        }
        Heightmap.populateHeightmaps(chunk, java.util.EnumSet.of(Heightmap.Type.WORLD_SURFACE_WG, Heightmap.Type.OCEAN_FLOOR_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    // 高度查询和实际填充始终走同一个 4×8×4 网格，避免结构定位漂移。
    private static BlockState[] sample(ClassicTerrain terrain, int x, int z) {
        int qx = x >> 2;
        int qz = z >> 2;
        double[] a = terrain.column(qx, qz);
        double[] b = terrain.column(qx + 1, qz);
        double[] c = terrain.column(qx, qz + 1);
        double[] d = terrain.column(qx + 1, qz + 1);
        double fx = (x & 3) * 0.25;
        double fz = (z & 3) * 0.25;
        BlockState[] states = new BlockState[TERRAIN_HEIGHT];
        for (int y = 0; y < TERRAIN_HEIGHT; y++) {
            int k = y >> 3;
            double density = MathHelper.lerp3((y & 7) * 0.125, fx, fz, a[k], a[k + 1], b[k], b[k + 1],
                    c[k], c[k + 1], d[k], d[k + 1]);
            states[y] = (density > 0 ? Blocks.STONE : y < SEA ? Blocks.WATER : Blocks.AIR).getDefaultState();
        }
        return states;
    }

    @Override
    public void buildSurface(ChunkRegion region, StructureAccessor structures, NoiseConfig noise, Chunk chunk) {
        this.world.terrain().surface.build(chunk);
    }

    @Override
    public void carve(ChunkRegion region, long seed, NoiseConfig noise, BiomeAccess access,
                      StructureAccessor structures, Chunk chunk, GenerationStep.Carver step) {
        if (step == GenerationStep.Carver.AIR) {
            this.world.caves().carve(chunk);
        }
    }

    @Override
    public void generateFeatures(StructureWorldAccess region, Chunk chunk, StructureAccessor structures) {
        ClassicPopulation.decorate(region, chunk, this, this.world);
        super.generateFeatures(region, chunk, structures);
    }

    @Override
    public void populateEntities(ChunkRegion region) {
        ChunkPos pos = region.getCenterPos();
        RegistryEntry<Biome> biome = region.getBiome(pos.getStartPos().withY(SEA));
        ChunkRandom random = new ChunkRandom(new CheckedRandom(0));
        random.setPopulationSeed(region.getSeed(), pos.getStartX(), pos.getStartZ());
        SpawnHelper.populateEntities(region, biome, pos, random);
    }

    @Override
    public int getHeight(int x, int z, Heightmap.Type type, HeightLimitView view, NoiseConfig noise) {
        BlockState[] states = sample(this.world.terrain(), x, z);
        for (int y = Math.min(TERRAIN_HEIGHT, view.getTopY()) - 1; y >= Math.max(0, view.getBottomY()); y--) {
            if (type.getBlockPredicate().test(states[y])) {
                return y + 1;
            }
        }
        return view.getBottomY();
    }

    @Override
    public VerticalBlockSample getColumnSample(int x, int z, HeightLimitView view, NoiseConfig noise) {
        return new VerticalBlockSample(0, sample(this.world.terrain(), x, z));
    }

    @Override
    public int getWorldHeight() {
        return 256;
    }

    @Override
    public int getMinimumY() {
        return 0;
    }

    @Override
    public int getSeaLevel() {
        return SEA;
    }

    @Override
    public void getDebugHudText(List<String> text, NoiseConfig noise, BlockPos pos) {
        text.add("MITE R196 / " + this.world.layers().atBlock(pos.getX(), pos.getZ()));
    }
}
