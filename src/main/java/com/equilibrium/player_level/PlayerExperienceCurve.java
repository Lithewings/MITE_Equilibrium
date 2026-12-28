package com.equilibrium.player_level;

/**
 * 等级、经验条进度和经验点数之间的换算。只做数学计算，不读写玩家。
 * 进度使用 0 到 1 的比例，等级起点指进度为 0 时的累计经验。
 */
public final class PlayerExperienceCurve {
    // 从 0 级升到 1 级需要的点数，也是每升一级增加的需求量。
    private static final int XP_STEP = 10;

    // 负等级每级的跨度。死亡扣多少点由 PlayerDeathPenalty 单独决定。
    static final int NEGATIVE_LEVEL_XP = 20;

    // 负经验写入、等级指令和属性惩罚共用这个下限。
    static final int MIN_LEVEL = -40;

    private PlayerExperienceCurve() {}

    /** 从当前等级升到下一级所需的点数。 */
    public static int getNextLevelExperience(int level) {
        return level < 0 ? NEGATIVE_LEVEL_XP : XP_STEP * (level + 1);
    }

    /** 正等级累加每一级的需求，负等级按固定跨度向零级以下延伸。 */
    public static double getExperienceForLevel(int level) {
        if (level < 0) return level * NEGATIVE_LEVEL_XP;
        return (XP_STEP / 2.0) * level * (level + 1.0);
    }

    /**
     * 死亡扣级后重算总经验。正等级沿用原来的双精度乘法顺序和截断方式，
     * 负等级四舍五入，避免经验条的浮点误差让玩家多欠一点。
     */
    public static double calculateTotalExperience(int level, float progress) {
        if (level < 0) return getExperienceForLevel(level) + Math.round(progress * NEGATIVE_LEVEL_XP);
        int points = (int) ((double) progress * XP_STEP * (level + 1.0));
        return getExperienceForLevel(level) + points;
    }

    /**
     * 硬币资格判断和负经验结算需要还原到最接近的整数点数。
     * 例如 0 级进度为 0.7F 时应得到 7 点，直接截断可能只得到 6 点。
     */
    public static int calculateAvailableExperience(int level, float progress) {
        int points = Math.round(progress * getNextLevelExperience(level));
        return (int) (getExperienceForLevel(level) + points);
    }
}
