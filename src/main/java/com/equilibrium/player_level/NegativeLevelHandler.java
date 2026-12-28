package com.equilibrium.player_level;

import net.minecraft.entity.player.PlayerEntity;

import static com.equilibrium.player_level.PlayerExperienceCurve.MIN_LEVEL;
import static com.equilibrium.player_level.PlayerExperienceCurve.NEGATIVE_LEVEL_XP;

/**
 * 负经验的写入、跨零结算和等级指令修正。
 * 死亡、重生复制和经验收支都通过这里写入非正经验，确保等级、进度、总经验一致。
 */
public final class NegativeLevelHandler {
    private NegativeLevelHandler() {}

    /**
     * 将总经验限制在最低等级与零之间。负数必须向下取整：
     * -1 点对应 -1 级、进度 19/20，普通整数除法会错误地得到 0 级。
     */
    public static void setNonPositiveExperience(PlayerEntity player, int experience) {
        int total = Math.clamp(experience, MIN_LEVEL * NEGATIVE_LEVEL_XP, 0);
        player.experienceLevel = Math.floorDiv(total, NEGATIVE_LEVEL_XP);
        player.experienceProgress = Math.floorMod(total, NEGATIVE_LEVEL_XP) / (float) NEGATIVE_LEVEL_XP;
        player.totalExperience = total;
    }

    /**
     * 只在当前等级为负时调用。普通扣费不增加欠款，死亡扣点由 PlayerDeathPenalty 处理。
     * @return 补足负经验后交给原版的剩余点数。例如从 -35 点获得 50 点，返回 15。
     */
    public static int addExperienceWhileNegative(PlayerEntity player, int amount) {
        int total = PlayerExperienceHelper.getAvailableExperience(player) + Math.max(amount, 0);
        int remainder = Math.max(total, 0);
        setNonPositiveExperience(player, total);

        // 原版会给余量计分。这里沿用原有计分规则，负数扣费仍影响分数。
        player.addScore(amount - remainder);
        return remainder;
    }

    /** 从负等级增减等级时，保留经验条比例，避免原版把负等级直接归零。 */
    public static void addLevelsWhileNegative(PlayerEntity player, int levels) {
        long newLevel = (long) PlayerExperienceHelper.getLevel(player) + levels;
        player.experienceLevel = Math.clamp(newLevel, MIN_LEVEL, Integer.MAX_VALUE);
        updateExperienceAfterLevelCommand(player);
    }

    /** 指令改变等级或进度后，按新等级每级所需的点数重算进度和总经验。 */
    public static void updateExperienceAfterLevelCommand(PlayerEntity player) {
        int level = PlayerExperienceHelper.getLevel(player);
        int next = PlayerExperienceCurve.getNextLevelExperience(level);
        // 从 -1 级切换到 0 级时，19/20 最多折算为 9/10，避免四舍五入到满条。
        int points = Math.min(Math.round(player.experienceProgress * next), next - 1);
        player.experienceProgress = (float) points / next;
        player.totalExperience = (int) (PlayerExperienceCurve.getExperienceForLevel(level) + points);
    }
}
