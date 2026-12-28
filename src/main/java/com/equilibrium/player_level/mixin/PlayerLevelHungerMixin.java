package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.PlayerExperienceHelper;
import com.equilibrium.player_level.PlayerLevelBonus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
public abstract class PlayerLevelHungerMixin {
    @Shadow private int foodLevel;
    @Shadow private float saturationLevel;

    @Inject(method = "tick", at = @At("HEAD"))
    private void clampHungerToLevel(Player player, CallbackInfo ci) {
        int level = PlayerExperienceHelper.getLevel(player);
        int maxFoodLevel = PlayerLevelBonus.getMaxFoodLevel(level);
        this.foodLevel = Mth.clamp(this.foodLevel, 0, maxFoodLevel);
        this.saturationLevel = Mth.clamp(this.saturationLevel, 0.0F, PlayerLevelBonus.getMaxSaturation(level));
    }
}
