package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.PlayerExperienceHelper;
import com.equilibrium.player_level.PlayerLevelBonus;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.player.PlayerEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(InGameHud.class)
public abstract class PlayerLevelHudMixin {
    @Shadow @Nullable protected abstract PlayerEntity getCameraPlayer();

    // 仅放宽原版的等级显示条件，继续由原版绘制带负号的数字，零级仍隐藏。
    @ModifyConstant(method = "renderExperienceLevel", constant = @Constant(intValue = 0,
            expandZeroConditions = Constant.Condition.LESS_THAN_OR_EQUAL_TO_ZERO))
    private int showNegativeLevel(int threshold, @Local(ordinal = 0) int level) {
        return level < 0 ? Integer.MIN_VALUE : threshold;
    }

    @ModifyConstant(method = "renderExperienceLevel", constant = @Constant(intValue = 8453920))
    private int negativeLevelColor(int color, @Local(ordinal = 0) int level) {
        return level < 0 ? 0xFF1313 : color;
    }

    @ModifyConstant(method = "renderFood", constant = @Constant(intValue = 10))
    private int getFoodIconCount(int original) {
        var player = getCameraPlayer();
        if (player == null) return original;
        player.getHungerManager().update(player);
        return PlayerLevelBonus.getMaxFoodLevel(PlayerExperienceHelper.getLevel(player)) / 2;
    }
}
