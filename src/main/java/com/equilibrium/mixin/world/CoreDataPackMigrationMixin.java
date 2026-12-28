package com.equilibrium.mixin.world;

import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.DataPackSettings;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

import static com.equilibrium.OnServerInitialize.MOD_ID;

@Mixin(MinecraftServer.class)
public abstract class CoreDataPackMigrationMixin {
    @Unique
    private static final String CORE_PACK = MOD_ID + ":core";
    @Unique
    private static final String VANILLA_PACK = MOD_ID + ":vanilla_dimensions";
    @Unique
    private static final String CLASSIC_PACK = MOD_ID + ":classic_world";

    // 原版会把新发现的数据包追加到列表末尾，可能盖过玩家的高优先级包。
    // 在解析存档顺序前合并旧 ID。优先保留玩家已选的 Core 位置，其次沿用原版修改包的位置。
    @ModifyVariable(
            method = "loadDataPacks(Lnet/minecraft/resource/ResourcePackManager;Lnet/minecraft/resource/DataConfiguration;ZZ)Lnet/minecraft/resource/DataConfiguration;",
            at = @At("HEAD"), argsOnly = true
    )
    private static DataConfiguration miteequilibrium$migrateCorePack(DataConfiguration configuration) {
        DataPackSettings packs = configuration.dataPacks();
        List<String> enabled = packs.getEnabled();
        if (!enabled.contains(VANILLA_PACK) && !enabled.contains(CLASSIC_PACK)) {
            return configuration;
        }

        List<String> migrated = new ArrayList<>(enabled);
        if (!enabled.contains(CORE_PACK)) {
            String previous = enabled.contains(VANILLA_PACK) ? VANILLA_PACK : CLASSIC_PACK;
            migrated.set(enabled.indexOf(previous), CORE_PACK);
        }
        migrated.removeIf(id -> id.equals(VANILLA_PACK) || id.equals(CLASSIC_PACK));
        List<String> disabled = packs.getDisabled().stream()
                .filter(id -> !id.equals(VANILLA_PACK) && !id.equals(CLASSIC_PACK) && !id.equals(CORE_PACK))
                .toList();
        return new DataConfiguration(new DataPackSettings(migrated, disabled), configuration.enabledFeatures());
    }
}
