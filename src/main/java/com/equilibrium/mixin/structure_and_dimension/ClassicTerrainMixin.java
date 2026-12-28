package com.equilibrium.mixin.structure_and_dimension;

import com.equilibrium.worldgen.classic.ClassicBiomeSource;
import com.equilibrium.worldgen.classic.ClassicChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// 兼容早期存档使用的 minecraft:noise + classic_164 群系源组合。新世界直接使用独立生成器。
@Mixin(LevelStem.class)
public abstract class ClassicTerrainMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static ChunkGenerator miteequilibrium$readLegacyPreset(ChunkGenerator generator) {
        if (generator instanceof NoiseBasedChunkGenerator && generator.getBiomeSource() instanceof ClassicBiomeSource source) {
            return new ClassicChunkGenerator(source);
        }
        return generator;
    }
}
