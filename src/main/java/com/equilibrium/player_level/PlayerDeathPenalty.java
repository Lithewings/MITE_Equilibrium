package com.equilibrium.player_level;

import net.minecraft.entity.player.PlayerEntity;

/**
 * 死亡时的背包保留条件和经验惩罚。PlayerExperienceMixin 负责实际掉落物品。
 * 首次死亡按 StateSaverAndLoader 的存档共享计数判断，保留物品和经验。
 * <p>后续死亡按死亡前等级分段：
 * <ul>
 *     <li>零级及负等级：掉落物品，扣除固定经验点。</li>
 *     <li>1～5 级：掉落物品，经验由原版处理。</li>
 *     <li>6～34 级：保留物品，回到 5 级，经验条进度归零。</li>
 *     <li>35 级及以上：保留物品，扣级并保留经验条百分比。</li>
 * </ul>
 * 重生后的状态效果由 PlayerLevelRespawnMixin 处理。
 */
public final class PlayerDeathPenalty {
    // 从 6 级起保留背包。降到 5 级后再次死亡按原版处理。
    private static final int KEEP_INVENTORY_LEVEL = 6;
    private static final int RESPAWN_LEVEL = 5;
    // 从该等级起，死亡只扣固定等级并保留经验条进度。
    private static final int HIGH_LEVEL_THRESHOLD = 35;
    // 高等级死亡扣除的等级数。
    private static final int HIGH_LEVEL_PENALTY = 5;
    // 零级及负等级死亡扣除的经验点数，与每个负等级的跨度独立。
    private static final int DEATH_EXPERIENCE_LOSS = 20;

    private PlayerDeathPenalty() {}

    public static boolean shouldKeepInventory(int level, boolean firstDeath) {
        return firstDeath || level >= KEEP_INVENTORY_LEVEL;
    }

    /** 在物品掉落处理之后调用。首次死亡、原版重生和模组结算互斥。 */
    public static void applyDeathPenalty(PlayerEntity player, boolean firstDeath) {
        if (firstDeath) return;

        int level = PlayerExperienceHelper.getLevel(player);
        if (level <= 0) {
            applyNonPositiveLevelPenalty(player);
        } else if (level < KEEP_INVENTORY_LEVEL) {
            // 不提前清零，否则会改变原版掉落的经验球数量。
            return;
        } else {
            applyPositiveLevelPenalty(player, level);
        }
    }

    private static void applyNonPositiveLevelPenalty(PlayerEntity player) {
        // 从当前进度扣点。例如 0 级已有 5 点，死亡后剩 -15 点。
        int remaining = PlayerExperienceHelper.getAvailableExperience(player) - DEATH_EXPERIENCE_LOSS;
        NegativeLevelHandler.setNonPositiveExperience(player, remaining);
    }

    private static void applyPositiveLevelPenalty(PlayerEntity player, int level) {
        if (level >= HIGH_LEVEL_THRESHOLD) {
            player.experienceLevel = level - HIGH_LEVEL_PENALTY;
        } else {
            player.experienceLevel = RESPAWN_LEVEL;
            player.experienceProgress = 0.0F;
        }
        // 按重生后的等级和进度重算总经验，5 级空条仍有 150 点经验。
        player.totalExperience = (int) PlayerExperienceCurve.calculateTotalExperience(player.experienceLevel, player.experienceProgress);
    }
}
