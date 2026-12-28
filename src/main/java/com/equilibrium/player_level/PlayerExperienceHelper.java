package com.equilibrium.player_level;

import net.minecraft.entity.player.PlayerEntity;

/**
 * 物品、容器和指令访问玩家经验的公共入口。
 * 读取余额前先区分用途：工具强化等读取存档总经验，硬币合成按等级和进度计算。
 */
public final class PlayerExperienceHelper {
    private PlayerExperienceHelper() {}

    /** 返回当前等级，允许负值。 */
    public static int getLevel(PlayerEntity player) {
        return player.experienceLevel;
    }

    /** 返回玩家实际记录的总经验，供工具强化、附魔、指令和重生判断使用。 */
    public static int getTotalExperience(PlayerEntity player) {
        return player.totalExperience;
    }

    /**
     * 原版附魔台或铁砧扣级后，记录的总经验可能仍是消费前的数值。
     * 硬币合成按当前等级和经验条判断余额，只读不回写，防止重复消费。
     */
    public static int getAvailableExperience(PlayerEntity player) {
        return PlayerExperienceCurve.calculateAvailableExperience(getLevel(player), player.experienceProgress);
    }

    /** 正数增加经验，负数扣除经验。通过游戏入口结算，负等级由 PlayerExperienceMixin 接管。 */
    public static void addExperience(PlayerEntity player, int amount) {
        player.addExperience(amount);
    }
}
