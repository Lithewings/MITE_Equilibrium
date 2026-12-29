package com.equilibrium.worldgen.classic;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;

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
    protected MapCodec<ClassicChunkGenerator> codec() {
        return CODEC;
    }

    ClassicBiome biomeAt(int x, int z) {
        return this.world.layers().atBlock(x, z);
    }

    // 生成器反序列化时还没有世界种子。区块任务启动前，给本世界的各阶段绑定同一份采样器。
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structures,
                                                                           RandomState noise, long seed) {
        ClassicWorld seeded = new ClassicWorld(seed, this.source.largeBiomes());
        this.source.bind(seeded.layers());
        this.world = seeded;
        return super.createState(structures, noise, seed);
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState noise, StructureManager structures, ChunkAccess chunk) {
        ClassicTerrain terrain = this.world.terrain();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int startX = chunk.getPos().getMinBlockX();
        int startZ = chunk.getPos().getMinBlockZ();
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
        Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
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
            double density = Mth.lerp3((y & 7) * 0.125, fx, fz, a[k], a[k + 1], b[k], b[k + 1],
                    c[k], c[k + 1], d[k], d[k + 1]);
            states[y] = (density > 0 ? Blocks.STONE : y < SEA ? Blocks.WATER : Blocks.AIR).defaultBlockState();
        }
        return states;
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState noise, ChunkAccess chunk) {
        this.world.terrain().surface.build(chunk);
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState noise, BiomeManager access,
                      StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
        if (step == GenerationStep.Carving.AIR) {
            this.world.caves().carve(chunk);
        }
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel region, ChunkAccess chunk, StructureManager structures) {
        ClassicPopulation.decorate(region, chunk, this, this.world);
        super.applyBiomeDecoration(region, chunk, structures);
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        ChunkPos pos = region.getCenter();
        Holder<Biome> biome = region.getBiome(pos.getBlockAt(0, SEA, 0));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0));
        random.setDecorationSeed(region.getSeed(), pos.getMinBlockX(), pos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, biome, pos, random);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor view, RandomState noise) {
        BlockState[] states = sample(this.world.terrain(), x, z);
        for (int y = Math.min(TERRAIN_HEIGHT, view.getMaxBuildHeight()) - 1; y >= Math.max(0, view.getMinBuildHeight()); y--) {
            if (type.isOpaque().test(states[y])) {
                return y + 1;
            }
        }
        return view.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor view, RandomState noise) {
        return new NoiseColumn(0, sample(this.world.terrain(), x, z));
    }

    @Override
    public int getGenDepth() {
        return 256;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getSeaLevel() {
        return SEA;
    }

    @Override
    public void addDebugScreenInfo(List<String> text, RandomState noise, BlockPos pos) {
        text.add("MITE R196 / " + this.world.layers().atBlock(pos.getX(), pos.getZ()));
    }
}
