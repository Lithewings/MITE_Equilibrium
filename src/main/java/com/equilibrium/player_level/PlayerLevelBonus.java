package com.equilibrium.player_level;

/** 玩家经验等级提供的属性与速度加成，客户端和服务端共用。 */
public final class PlayerLevelBonus {
    public static final float MAX_BASE_ATTACK_DAMAGE = 2F;

    private PlayerLevelBonus() {}

    /** R196：每降一级，采掘速度、合成速度和近战伤害相对零级减少 2%。 */
    public static float getNegativeLevelMultiplier(int level) {
        return 1F + Math.clamp(level, PlayerExperienceCurve.MIN_LEVEL, 0) * 0.02F;
    }

    // 生命、饱食度和饱和度目前共用同一条成长曲线。
    private static int getSharedLimit(int level) {
        return level >= 35 ? 20 : 6 + (Math.max(level, 0) / 5) * 2;
    }

    public static int getMaxHealth(int level) {
        return getSharedLimit(level);
    }

    public static int getMaxFoodLevel(int level) {
        return getSharedLimit(level);
    }

    public static int getMaxSaturation(int level) {
        return getSharedLimit(level);
    }

    public static float getBaseAttackDamage(int level) {
        level = Math.max(level, 0);
        double damage = level <= 5 ? 1 + level * 0.05 : 1.25 + level * 0.01;
        return (float) Math.min(damage, MAX_BASE_ATTACK_DAMAGE);
    }

    public static float getMiningSpeedMultiplier(int level) {
        if (level < 0) return getNegativeLevelMultiplier(level);
        return level < 35 ? 1 + level * 0.1F : 1.35F + level * 0.1F;
    }

    public static float getCraftingSpeedMultiplier(int level) {
        if (level < 0) return getNegativeLevelMultiplier(level);
        return 1F + 0.05F * Math.min(level, 200);
    }

    public static float getNightVisionBonus(int level) {
        return Math.clamp(level * 0.01F, 0, 1);
    }
}
