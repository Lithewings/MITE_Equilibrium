package com.equilibrium.difficulty_entry;

import net.minecraft.world.level.GameRules;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.equilibrium.difficulty_entry.DifficultyEntryUtil.onGameRuleChangedForBoolean;

public class DifficultyEntryRegister {

    private static final GameRules.Category BASIC_CATEGORY = GameRules.Category.MISC;
    private static final GameRules.Category EXTRA_CATEGORY = GameRules.Category.MISC;

    // ---------- Basic 规则 ----------
    public static final GameRules.Key<GameRules.BooleanValue> DISABLE_ALWAYS_NIGHT_VISION =
            registerDifficultyEntry("disableAlwaysNightVision", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_CRAFTING_TIME_AND_LEVEL =
            registerDifficultyEntry("enableCraftingTimeAndLevel", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_SLOW_BREAKING_SPEED =
            registerDifficultyEntry("enableSlowBreakingSpeed", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_CROP_ILLNESS =
            registerDifficultyEntry("enableCropIllness", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_ADVANCE_ANIMAL_AI =
            registerDifficultyEntry("enableAdvanceAnimalAI", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_RESTRICT_VILLAGE_GEN =
            registerDifficultyEntry("enableRestrictVillageGen", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_PHYTONUTRIENT =
            registerDifficultyEntry("enablePhytonutrient", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_BLOOD_MOON_THUNDER =
            registerDifficultyEntry("enableBloodMoonThunder", BASIC_CATEGORY, true);

    public static final GameRules.Key<GameRules.BooleanValue> DISABLE_PLAYER_TELEPORT =
            registerDifficultyEntry("disablePlayerTeleport", BASIC_CATEGORY, true);

    // ---------- Extra 规则 ----------
    public static final GameRules.Key<GameRules.BooleanValue> DISABLE_VILLAGE_AND_PILLAGE =
            registerDifficultyEntry("disableVillageAndPillage", EXTRA_CATEGORY, false);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_MORE_SL_DAMAGE =
            registerDifficultyEntry("enableMoreSlDamage", EXTRA_CATEGORY, false);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_NO_ANIMALS =
            registerDifficultyEntry("enableNoAnimals", EXTRA_CATEGORY, false);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_MORE_RAIN_WEATHER =
            registerDifficultyEntry("enableMoreRainWeather", EXTRA_CATEGORY, false);

    public static final GameRules.Key<GameRules.BooleanValue> DISABLE_CROP_GROW =
            registerDifficultyEntry("disableCropGrow", EXTRA_CATEGORY, false);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_UNIVERSAL_AGGRO =
            registerDifficultyEntry("enableUniversalAggro", EXTRA_CATEGORY, false);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_ANVIL_LEVEL =
            registerDifficultyEntry("enableAnvilLevel", EXTRA_CATEGORY, false);

    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_ADVANCED_ENCHANTING_TABLE =
            registerDifficultyEntry("enableAdvancedEnchantingTable", EXTRA_CATEGORY, false);

    // 保持固定顺序，避免同步和遍历顺序受集合哈希影响
    private static final List<GameRules.Key<GameRules.BooleanValue>> ORDERED_ENTRY_KEYS = List.of(
            DISABLE_ALWAYS_NIGHT_VISION,
            ENABLE_CRAFTING_TIME_AND_LEVEL,
            ENABLE_SLOW_BREAKING_SPEED,
            ENABLE_CROP_ILLNESS,
            ENABLE_ADVANCE_ANIMAL_AI,
            ENABLE_RESTRICT_VILLAGE_GEN,
            ENABLE_PHYTONUTRIENT,
            ENABLE_BLOOD_MOON_THUNDER,
            DISABLE_PLAYER_TELEPORT,
            DISABLE_VILLAGE_AND_PILLAGE,
            ENABLE_MORE_SL_DAMAGE,
            ENABLE_NO_ANIMALS,
            ENABLE_MORE_RAIN_WEATHER,
            DISABLE_CROP_GROW,
            ENABLE_UNIVERSAL_AGGRO,
            ENABLE_ANVIL_LEVEL,
            ENABLE_ADVANCED_ENCHANTING_TABLE
    );

    // ---------- 分组集合 ----------
    public static final Set<GameRules.Key<GameRules.BooleanValue>> ALL_EXTRA_ENTRY_KEYS =
            Set.of(
                    DISABLE_VILLAGE_AND_PILLAGE,
                    ENABLE_MORE_SL_DAMAGE,
                    ENABLE_NO_ANIMALS,
                    ENABLE_MORE_RAIN_WEATHER,
                    DISABLE_CROP_GROW,
                    ENABLE_UNIVERSAL_AGGRO,
                    ENABLE_ANVIL_LEVEL,
                    ENABLE_ADVANCED_ENCHANTING_TABLE
            );

    public static final Set<GameRules.Key<GameRules.BooleanValue>> ALL_BASIC_ENTRY_KEYS =
            Set.of(
                    DISABLE_ALWAYS_NIGHT_VISION,
                    ENABLE_CROP_ILLNESS,
                    ENABLE_CRAFTING_TIME_AND_LEVEL,
                    ENABLE_SLOW_BREAKING_SPEED,
                    ENABLE_ADVANCE_ANIMAL_AI,
                    ENABLE_RESTRICT_VILLAGE_GEN,
                    ENABLE_PHYTONUTRIENT,
                    ENABLE_BLOOD_MOON_THUNDER,
                    DISABLE_PLAYER_TELEPORT
            );

    public static final Set<GameRules.Key<GameRules.BooleanValue>> ALL_THE_KEYS =
            Stream.concat(ALL_EXTRA_ENTRY_KEYS.stream(), ALL_BASIC_ENTRY_KEYS.stream())
                    .collect(Collectors.toUnmodifiableSet());

    // ---------- 名称 -> Key 映射 ----------
    // 直接复用已注册规则的 Key 标识，供服务端与客户端网络同步查表使用
    public static final Map<String, GameRules.Key<GameRules.BooleanValue>> GET_ALL_ENTRY_KEY =
            buildEntryKeyMap(ORDERED_ENTRY_KEYS);

    // TODO(remove-next-version): 临时旧版 NeoForge 存档升级与旧 /gamerule 命令兼容映射，仅用于本版本迁移，下个版本连同 GameRulesMigrationMixin、ServerCommands 旧别名一并删除
    @Deprecated(forRemoval = true)
    public static final Map<String, GameRules.Key<GameRules.BooleanValue>> LEGACY_NEOFORGE_KEY_TO_CANONICAL =
            buildLegacyNeoForgeKeyMap();

    private static GameRules.Key<GameRules.BooleanValue> registerDifficultyEntry(
            String ruleId,
            GameRules.Category category,
            boolean defaultValue) {
        return GameRules.register(
                ruleId,
                category,
                GameRules.BooleanValue.create(defaultValue, (server, booleanRule) -> {
                    onGameRuleChangedForBoolean(server, booleanRule, ruleId);
                })
        );
    }

    private static Map<String, GameRules.Key<GameRules.BooleanValue>> buildEntryKeyMap(
            List<GameRules.Key<GameRules.BooleanValue>> keys) {
        Map<String, GameRules.Key<GameRules.BooleanValue>> entryKeyMap = new LinkedHashMap<>();
        for (GameRules.Key<GameRules.BooleanValue> key : keys) {
            entryKeyMap.put(key.getId(), key);
        }
        return Collections.unmodifiableMap(entryKeyMap);
    }

    // TODO(remove-next-version): 临时旧版 NeoForge 键映射构造器，下个版本删除
    @Deprecated(forRemoval = true)
    private static Map<String, GameRules.Key<GameRules.BooleanValue>> buildLegacyNeoForgeKeyMap() {
        Map<String, GameRules.Key<GameRules.BooleanValue>> legacyKeyMap = new LinkedHashMap<>();
        legacyKeyMap.put("basicDisableAlwaysNightVision", DISABLE_ALWAYS_NIGHT_VISION);
        legacyKeyMap.put("basicEnableCraftingTimeAndLevel", ENABLE_CRAFTING_TIME_AND_LEVEL);
        legacyKeyMap.put("basicEnableSlowBreakingSpeed", ENABLE_SLOW_BREAKING_SPEED);
        legacyKeyMap.put("basicEnableCropIllness", ENABLE_CROP_ILLNESS);
        legacyKeyMap.put("basicEnableAdvanceAnimalAI", ENABLE_ADVANCE_ANIMAL_AI);
        legacyKeyMap.put("basicEnableRestrictVillageGen", ENABLE_RESTRICT_VILLAGE_GEN);
        legacyKeyMap.put("basicEnablePhytonutrient", ENABLE_PHYTONUTRIENT);
        legacyKeyMap.put("basicEnableBloodMoonThunder", ENABLE_BLOOD_MOON_THUNDER);
        legacyKeyMap.put("basicDisablePlayerTeleport", DISABLE_PLAYER_TELEPORT);

        legacyKeyMap.put("extraDisableVillageAndPillage", DISABLE_VILLAGE_AND_PILLAGE);
        legacyKeyMap.put("extraEnableMoreSlDamage", ENABLE_MORE_SL_DAMAGE);
        legacyKeyMap.put("extraEnableNoAnimals", ENABLE_NO_ANIMALS);
        legacyKeyMap.put("extraEnableMoreRainWeather", ENABLE_MORE_RAIN_WEATHER);
        legacyKeyMap.put("extraDisableCropGrow", DISABLE_CROP_GROW);
        legacyKeyMap.put("extraEnableUniversalAggro", ENABLE_UNIVERSAL_AGGRO);
        legacyKeyMap.put("extraEnableAnvilLevel", ENABLE_ANVIL_LEVEL);
        legacyKeyMap.put("extraEnableAdvancedEnchantingTable", ENABLE_ADVANCED_ENCHANTING_TABLE);
        return Collections.unmodifiableMap(legacyKeyMap);
    }

    public static void initGameRules() {

    }
}