package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.PlayerExperienceHelper;
import com.equilibrium.player_level.PlayerLevelBonus;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HungerManager.class)
public abstract class PlayerLevelHungerMixin {
    @Shadow private int foodLevel;
    @Shadow private float saturationLevel;

    @Inject(method = "update", at = @At("HEAD"))
    private void clampHungerToLevel(PlayerEntity player, CallbackInfo ci) {
        int level = PlayerExperienceHelper.getLevel(player);
        int maxFoodLevel = PlayerLevelBonus.getMaxFoodLevel(level);
        int maxSaturation = PlayerLevelBonus.getMaxSaturation(level);
        this.foodLevel = MathHelper.clamp(this.foodLevel, 0, maxFoodLevel);
        this.saturationLevel = MathHelper.clamp(this.saturationLevel, 0.0F, maxSaturation);
    }
}
