package com.equilibrium.mixin.world;

import com.equilibrium.OnServerInitialize;
import com.equilibrium.difficulty_entry.DifficultyEntryRegister;
import com.mojang.serialization.DynamicLike;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.Optional;

// TODO(remove-next-version): 临时旧版 NeoForge 存档升级迁移 Mixin，仅用于本版本将旧键迁入统一键；
// 下个版本删除本文件，并同步移除 miteequilibrium.mixins.json 中的 "world.GameRulesMigrationMixin"。
@Deprecated(forRemoval = true)
@SuppressWarnings("removal")
@Mixin(GameRules.class)
public abstract class GameRulesMigrationMixin {

    @Shadow
    public abstract <T extends GameRules.Value<T>> T getRule(GameRules.Key<T> key);

    // 读取存档 GameRules 时，在首次被玩法逻辑读取前将旧 NeoForge 难度词条键迁移到统一键。
    // 优先级：统一键（包括显式 false） > 旧 NeoForge 键 > 既有默认值。保存时只会写回已注册的统一键。
    @Inject(method = "loadFromTag", at = @At("TAIL"))
    private void miteequilibrium$migrateLegacyDifficultyEntryRules(DynamicLike<?> dynamic, CallbackInfo ci) {
        int migratedCount = 0;

        for (Map.Entry<String, GameRules.Key<GameRules.BooleanValue>> entry
                : DifficultyEntryRegister.LEGACY_NEOFORGE_KEY_TO_CANONICAL.entrySet()) {
            String legacyRuleId = entry.getKey();
            GameRules.Key<GameRules.BooleanValue> canonicalKey = entry.getValue();
            String canonicalRuleId = canonicalKey.getId();

            if (dynamic.get(canonicalRuleId).asString().result().isPresent()) {
                continue;
            }

            Optional<String> legacyValue = dynamic.get(legacyRuleId).asString().result();
            if (legacyValue.isEmpty()) {
                continue;
            }

            GameRules.BooleanValue rule = this.getRule(canonicalKey);
            if (rule != null) {
                rule.set(Boolean.parseBoolean(legacyValue.get()), null);
                migratedCount++;
            }
        }

        if (migratedCount > 0) {
            OnServerInitialize.LOGGER.info(
                    "Migrated {} legacy NeoForge difficulty entry gamerules to unified keys.",
                    migratedCount
            );
        }
    }
}
